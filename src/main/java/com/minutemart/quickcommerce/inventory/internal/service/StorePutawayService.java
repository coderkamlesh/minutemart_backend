package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.dto.PutawayRequest;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferActor;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferPosting;
import com.minutemart.quickcommerce.inventory.internal.entity.StockMovement;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferAction;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import com.minutemart.quickcommerce.inventory.internal.repository.StockMovementRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockRepository;
import com.minutemart.quickcommerce.store.api.StoreStockApi;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.support.DataAccessUtils;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class StorePutawayService {
    private final TransferLifecycle lifecycle;
    private final StoreStockApi storeBins;
    private final StockRepository stocks;
    private final StockMovementRepository movements;
    private final TransferLedger ledger;
    private final NamedParameterJdbcTemplate db;

    public record Pending(UUID transferId, long version, UUID receiptId, UUID receiptItemId,
                          UUID skuId, UUID batchId, LocalDate expiryDate, String storageType,
                          BigDecimal packVolumeM3, long acceptedQuantity, long allocatedQuantity) {}
    public record Placement(UUID id, UUID receiptItemId, UUID binId, long quantity, BigDecimal packVolumeM3) {}
    private record Prior(UUID id, String requestHash) {}
    private record Target(UUID receiptItem, UUID bin) {}

    private static final String LINES = """
            SELECT t.id transfer_id, t.version, r.id receipt_id, i.id receipt_item_id, s.sku_id,
                   s.batch_id, b.expiry_date, l.storage_type, b.pack_volume_m3, i.accepted_quantity, i.allocated_quantity
            FROM inventory.stock_transfer t
            JOIN inventory.transfer_dispatch d ON d.transfer_id=t.id
            JOIN inventory.transfer_receipt r ON r.dispatch_id=d.id
            JOIN inventory.transfer_receipt_item i ON i.receipt_id=r.id
            JOIN inventory.transfer_dispatch_item di ON di.id=i.dispatch_item_id
            JOIN inventory.stock_transfer_allocation a ON a.id=di.allocation_id
            JOIN inventory.stock_transfer_item l ON l.id=a.transfer_item_id
            JOIN inventory.stock s ON s.id=a.stock_id
            JOIN inventory.inventory_batch b ON b.id=s.batch_id
            WHERE t.store_id=:store AND i.accepted_quantity>0
            """;

    public List<Pending> pending(UUID store, TransferActor actor, int page) {
        storeBins.requireRead(store, actor.accountId(), actor.roles());
        if (page < 0) {
            throw new TransferException(TransferError.TRANSFER_PAGE_INVALID);
        }
        return db.query(LINES + " AND i.allocated_quantity<i.accepted_quantity ORDER BY r.received_at,i.id LIMIT 100 OFFSET :offset",
                new MapSqlParameterSource("store", store)
                        .addValue("offset", page * 100L),
                new DataClassRowMapper<>(Pending.class));
    }

    public List<Pending> progress(UUID store, UUID transfer, UUID receipt, TransferActor actor) {
        storeBins.requireRead(store, actor.accountId(), actor.roles());
        return lines(store, transfer, receipt);
    }

    private List<Pending> lines(UUID store, UUID transfer, UUID receipt) {
        return db.query(LINES + " AND t.id=:transfer AND r.id=:receipt ORDER BY i.id",
                new MapSqlParameterSource("store", store)
                        .addValue("transfer", transfer)
                        .addValue("receipt", receipt),
                new DataClassRowMapper<>(Pending.class));
    }

    public List<StoreStockApi.Bin> compatible(UUID store, UUID transfer, UUID receipt, UUID item, TransferActor actor) {
        var line = progress(store, transfer, receipt, actor).stream()
                .filter(row -> row.receiptItemId().equals(item) && row.allocatedQuantity() < row.acceptedQuantity())
                .findFirst().orElseThrow(TransferLifecycle::missing);
        return storeBins.bins(store, line.storageType()).stream()
                .filter(bin -> bin.remainingM3().compareTo(line.packVolumeM3()) >= 0).toList();
    }

    public List<Placement> placements(UUID store, UUID transfer, UUID id, TransferActor actor) {
        storeBins.requireRead(store, actor.accountId(), actor.roles());
        return db.query("""
                SELECT i.id,i.receipt_item_id,i.bin_id,i.quantity,i.pack_volume_m3
                FROM inventory.transfer_putaway_item i JOIN inventory.transfer_putaway p ON p.id=i.putaway_id
                JOIN inventory.stock_transfer t ON t.id=p.transfer_id
                WHERE t.store_id=:store AND t.id=:transfer AND p.id=:id ORDER BY i.line_number
                """,
                new MapSqlParameterSource("store", store)
                        .addValue("transfer", transfer)
                        .addValue("id", id),
                new DataClassRowMapper<>(Placement.class));
    }

    public TransferPosting post(UUID store, UUID transferId, UUID receipt, TransferActor actor,
                                long version, PutawayRequest input) {
        var transfer = lifecycle.lock(transferId);
        if (!store.equals(transfer.getStoreId())) {
            throw TransferLifecycle.missing();
        }
        storeBins.requireKeeper(store, actor.accountId(), actor.roles());
        var hash = TransferRequestHash.digest(input.lines().toString());
        var prior = DataAccessUtils.optionalResult(db.query("""
                SELECT id, request_hash FROM inventory.transfer_putaway
                WHERE transfer_id=:transfer AND receipt_id=:receipt AND idempotency_key=:key
                """,
                new MapSqlParameterSource("transfer", transferId)
                        .addValue("receipt", receipt)
                        .addValue("key", input.idempotencyKey()),
                new DataClassRowMapper<>(Prior.class)));
        if (prior.isPresent()) {
            if (!prior.get().requestHash().equals(hash)) {
                throw new TransferException(TransferError.TRANSFER_CONFLICT);
            }
            return new TransferPosting(prior.get().id(), false, ledger.details(transfer));
        }
        transfer.requireVersion(version);
        var source = new HashMap<UUID, Pending>();
        lines(store, transferId, receipt).forEach(row -> source.put(row.receiptItemId(), row));
        if (source.isEmpty()) {
            throw TransferLifecycle.missing();
        }
        var id = UUID.randomUUID();
        db.update("""
                INSERT INTO inventory.transfer_putaway
                    (id,transfer_id,receipt_id,idempotency_key,request_hash,completed_by) VALUES (:id,:transfer,:receipt,:key,:hash,:actor)
                """,
                new MapSqlParameterSource("id", id)
                        .addValue("transfer", transferId)
                        .addValue("receipt", receipt)
                        .addValue("key", input.idempotencyKey())
                        .addValue("hash", hash)
                        .addValue("actor", actor.accountId()));
        var seen = new HashSet<Target>();
        for (var line : input.lines()) {
            var row = source.get(line.receiptItemId());
            if (row == null || !seen.add(new Target(line.receiptItemId(), line.binId()))) {
                throw new TransferException(TransferError.TRANSFER_INVALID_LINES);
            }
            place(id, seen.size(), row, line, store, transfer.getDestinationLocationId(), actor.accountId());
        }
        lifecycle.record(transfer, TransferAction.PUTAWAY, id, actor.accountId());
        return new TransferPosting(id, true, ledger.details(transfer));
    }

    private void place(UUID id, int number, Pending row, PutawayRequest.Line line, UUID store, UUID location, UUID actor) {
        long packs = line.quantity();
        if (packs <= 0 || db.update("""
                UPDATE inventory.transfer_receipt_item SET allocated_quantity=allocated_quantity+:packs
                WHERE id=:item AND accepted_quantity-allocated_quantity>=:packs
                """,
                new MapSqlParameterSource("packs", packs)
                        .addValue("item", row.receiptItemId())) != 1) {
            throw new TransferException(TransferError.TRANSFER_INVALID_QUANTITY);
        }
        var volume = row.packVolumeM3().multiply(BigDecimal.valueOf(packs));
        storeBins.adjust(store, line.binId(), row.storageType(), volume, actor);
        var placement = UUID.randomUUID();
        db.update("""
                INSERT INTO inventory.transfer_putaway_item
                    (id,putaway_id,line_number,receipt_item_id,bin_id,quantity,pack_volume_m3)
                VALUES (:placement,:id,:line,:item,:bin,:packs,:volume)
                """,
                new MapSqlParameterSource("placement", placement)
                        .addValue("id", id)
                        .addValue("line", number)
                        .addValue("item", row.receiptItemId())
                        .addValue("bin", line.binId())
                        .addValue("packs", packs)
                        .addValue("volume", row.packVolumeM3()));
        stocks.ensureStock(UUID.randomUUID(), location, row.skuId(), row.batchId(), line.binId());
        var stock = stocks.lock(location, row.batchId(), line.binId());
        stock.receive(packs, InventoryDates.expired(row.expiryDate(), InventoryDates.today()));
        movements.save(StockMovement.placement(stock.getId(), placement, packs, actor, Instant.now()));
    }
}
