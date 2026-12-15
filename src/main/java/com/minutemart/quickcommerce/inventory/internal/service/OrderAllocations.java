package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.api.StockReservationApi;
import com.minutemart.quickcommerce.inventory.internal.enums.StockLocationType;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import com.minutemart.quickcommerce.inventory.internal.repository.StockLocationRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockQueries;
import com.minutemart.quickcommerce.inventory.internal.repository.StockRepository;
import com.minutemart.quickcommerce.store.api.StoreOperationsApi;
import com.minutemart.quickcommerce.store.api.StoreStockApi;
import com.minutemart.quickcommerce.store.api.StoreTransferApi;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OrderAllocations {
    private final StockRepository stocks;
    private final StockQueries stockQueries;
    private final StockLocationRepository locations;
    private final StoreTransferApi stores;
    private final StoreOperationsApi operations;
    private final StoreStockApi storage;
    private final NamedParameterJdbcTemplate db;

    private record Hold(UUID stockId, long quantity, LocalDate expiryDate) {}

    void allocate(UUID id, StockReservationApi.ReserveStockCommand command) {
        var lines = new TreeMap<UUID, Long>();
        command.lines().forEach(line -> lines.put(line.skuId(), line.quantity()));
        var store = command.storeId();
        var eligible = stores.eligibleStorage(store, lines.keySet());
        var location = locations.locationId(StockLocationType.STORE, store);
        if (location == null || !eligible.keySet().containsAll(lines.keySet()) || !operations.canAcceptOrders(store)) {
            throw new TransferException(TransferError.STOCK_UNAVAILABLE);
        }
        var bins = new HashMap<String, Set<UUID>>();
        for (var entry : lines.entrySet()) {
            var active = bins.computeIfAbsent(eligible.get(entry.getKey()), type -> {
                var ids = new HashSet<UUID>();
                storage.bins(store, type).forEach(bin -> ids.add(bin.id()));
                return ids;
            });
            reserve(id, location, entry.getKey(), entry.getValue(), active);
        }
        stocks.flush();
    }

    private void reserve(UUID id, UUID location, UUID sku, long requested, Set<UUID> active) {
        var item = UUID.randomUUID();
        db.update("""
                INSERT INTO inventory.stock_reservation_item(id,reservation_id,sku_id,requested_quantity)
                VALUES (:item,:reservation,:sku,:requested)
                """,
                new MapSqlParameterSource("item", item)
                        .addValue("reservation", id)
                        .addValue("sku", sku)
                        .addValue("requested", requested));
        long remaining = requested;
        for (var lot : stockQueries.fefo(location, sku, InventoryDates.today())) {
            if (!active.contains(lot.binId())) {
                continue;
            }
            var stock = stocks.lockById(lot.stockId());
            long packs = Math.min(remaining, stock.freePacks());
            if (packs == 0 || InventoryDates.expired(lot.expiryDate(), InventoryDates.today())) {
                continue;
            }
            stock.reserve(packs);
            db.update("""
                    INSERT INTO inventory.stock_reservation_allocation(id,reservation_item_id,stock_id,quantity)
                    VALUES (:allocation,:item,:stock,:packs)
                    """,
                    new MapSqlParameterSource("allocation", UUID.randomUUID())
                            .addValue("item", item)
                            .addValue("stock", stock.getId())
                            .addValue("packs", packs));
            remaining -= packs;
            if (remaining == 0) {
                return;
            }
        }
        throw new TransferException(TransferError.STOCK_UNAVAILABLE);
    }

    boolean expired(UUID id) {
        return db.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM inventory.stock_reservation_item i
                    JOIN inventory.stock_reservation_allocation a ON a.reservation_item_id=i.id
                    JOIN inventory.stock s ON s.id=a.stock_id JOIN inventory.inventory_batch b ON b.id=s.batch_id
                    WHERE i.reservation_id=:reservation AND b.expiry_date<:today)
                """,
                new MapSqlParameterSource("reservation", id)
                        .addValue("today", InventoryDates.today()), Boolean.class);
    }

    void release(UUID id, UUID store) {
        // Serialize against placement, multi-bin reservations and counts even when intake is suspended.
        storage.lockSite(store);
        var holds = db.query("""
                SELECT a.stock_id,a.quantity,b.expiry_date FROM inventory.stock_reservation_item i
                JOIN inventory.stock_reservation_allocation a ON a.reservation_item_id=i.id
                JOIN inventory.stock s ON s.id=a.stock_id JOIN inventory.inventory_batch b ON b.id=s.batch_id
                WHERE i.reservation_id=:reservation ORDER BY s.id
                """,
                new MapSqlParameterSource("reservation", id),
                new DataClassRowMapper<>(Hold.class));
        for (var hold : holds) {
            stocks.lockById(hold.stockId()).release(hold.quantity(),
                    InventoryDates.expired(hold.expiryDate(), InventoryDates.today()));
        }
        stocks.flush();
    }
}
