package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.dto.Reconciliation;
import com.minutemart.quickcommerce.inventory.internal.repository.BalanceChecks;
import com.minutemart.quickcommerce.inventory.internal.repository.StockLocationRepository;
import com.minutemart.quickcommerce.store.api.StoreDemandApi;
import com.minutemart.quickcommerce.warehouse.api.WarehouseStockApi;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class InventoryInspection {
    private final StockSites sites;
    private final StockLocationRepository locations;
    private final StoreDemandApi stores;
    private final WarehouseStockApi warehouses;
    private final BalanceChecks checks;
    private final NamedParameterJdbcTemplate db;

    private record Volume(UUID binId, BigDecimal volume) {}
    private record Dispatch(UUID binId, BigDecimal total, BigDecimal settled) {}
    private record Fact(UUID id, UUID parent, UUID resource, long quantity) {}

    List<Reconciliation.Difference> inspect(StockSite site, boolean recover) {
        var differences = new ArrayList<Reconciliation.Difference>();
        var expected = new HashMap<UUID, BigDecimal>();
        if (site.store()) {
            approvals(site.id(), differences, recover);
        } else {
            handovers(site.id(), differences, expected, recover);
            releases(site.id(), differences, expected);
        }
        var location = locations.locationId(site.type(), site.id());
        if (location != null) {
            differences.addAll(checks.differences(location, InventoryDates.today()));
            db.query("""
                    SELECT s.bin_id,sum(s.on_hand_quantity*b.pack_volume_m3) volume
                    FROM inventory.stock s JOIN inventory.inventory_batch b ON b.id=s.batch_id
                    WHERE s.stock_location_id=:location GROUP BY s.bin_id
                    """,
                    new MapSqlParameterSource("location", location),
                    new DataClassRowMapper<>(Volume.class))
                    .forEach(row -> expected.merge(row.binId(), row.volume(), BigDecimal::add));
        }
        var actual = sites.occupancy(site);
        var bins = new HashSet<>(expected.keySet());
        bins.addAll(actual.keySet());
        for (var bin : bins) {
            differences.add(new Reconciliation.Difference("OCCUPANCY", bin,
                    expected.getOrDefault(bin, BigDecimal.ZERO), actual.getOrDefault(bin, BigDecimal.ZERO)));
        }
        return differences.stream().filter(Reconciliation.Difference::mismatch).toList();
    }

    private void approvals(UUID store, List<Reconciliation.Difference> issues, boolean recover) {
        var approvals = stores.settledApprovals(store);
        var saved = new HashMap<UUID, Fact>();
        db.query("""
                SELECT i.request_item_id id,t.replenishment_request_id parent,i.sku_id resource,i.approved_quantity quantity
                FROM inventory.stock_transfer_item i JOIN inventory.stock_transfer t ON t.id=i.transfer_id WHERE t.store_id=:store
                """,
                new MapSqlParameterSource("store", store),
                new DataClassRowMapper<>(Fact.class)).forEach(row -> saved.put(row.id(), row));
        var replayed = new HashSet<UUID>();
        for (var line : approvals) {
            var fact = saved.get(line.itemId());
            long actual = fact != null && fact.parent().equals(line.requestId()) && fact.resource().equals(line.skuId())
                    ? fact.quantity() : 0;
            if (line.approvedQuantity() != actual) {
                issues.add(new Reconciliation.Difference(fact == null ? "MISSING_APPROVAL" : "APPROVAL_CONFLICT",
                        line.itemId(), BigDecimal.valueOf(line.approvedQuantity()), BigDecimal.valueOf(actual)));
                if (recover && fact == null && replayed.add(line.requestId())) {
                    stores.replay(store, line.requestId());
                }
            }
        }
    }

    private void handovers(UUID site, List<Reconciliation.Difference> issues, Map<UUID, BigDecimal> expected,
                           boolean recover) {
        var placements = warehouses.placements(site);
        var saved = new HashMap<UUID, Fact>();
        db.query("""
                SELECT m.reference_id id,s.id parent,s.bin_id resource,m.quantity
                FROM inventory.stock_movement m JOIN inventory.stock s ON s.id=m.stock_id
                JOIN inventory.stock_location l ON l.id=s.stock_location_id
                WHERE l.location_type='WAREHOUSE' AND l.reference_id=:site AND m.reference_type='PUTAWAY_ITEM'
                """,
                new MapSqlParameterSource("site", site),
                new DataClassRowMapper<>(Fact.class)).forEach(row -> saved.put(row.id(), row));
        var replayed = new HashSet<UUID>();
        for (var line : placements) {
            var fact = saved.get(line.id());
            if (fact == null) {
                expected.merge(line.binId(), line.packVolumeM3().multiply(BigDecimal.valueOf(line.quantity())), BigDecimal::add);
                if (line.recent()) {
                    continue;
                }
                if (recover && replayed.add(line.putawayId())) {
                    warehouses.replay(site, line.putawayId());
                }
            }
            long actual = fact != null && fact.resource().equals(line.binId()) ? fact.quantity() : 0;
            if (actual != line.quantity()) {
                issues.add(new Reconciliation.Difference(fact == null ? "MISSING_HANDOVER" : "HANDOVER_CONFLICT",
                        line.id(), BigDecimal.valueOf(line.quantity()), BigDecimal.valueOf(actual)));
            }
        }
    }

    private void releases(UUID site, List<Reconciliation.Difference> issues, Map<UUID, BigDecimal> expected) {
        var released = new HashMap<UUID, BigDecimal>();
        warehouses.releases(site).forEach(row -> released.put(row.id(), row.releasedVolumeM3()));
        var sent = db.query("""
                SELECT i.bin_id,sum(i.volume_m3) total,
                    sum(CASE WHEN d.dispatched_at<=CURRENT_TIMESTAMP-interval '5 minutes' THEN i.volume_m3 ELSE 0 END) settled
                FROM inventory.transfer_dispatch_item i JOIN inventory.transfer_dispatch d ON d.id=i.dispatch_id
                JOIN inventory.stock_transfer t ON t.id=d.transfer_id WHERE t.warehouse_id=:site GROUP BY i.bin_id
                """,
                new MapSqlParameterSource("site", site),
                new DataClassRowMapper<>(Dispatch.class));
        for (var row : sent) {
            var amount = released.getOrDefault(row.binId(), BigDecimal.ZERO);
            released.remove(row.binId());
            if (amount.compareTo(row.settled()) < 0 || amount.compareTo(row.total()) > 0) {
                issues.add(new Reconciliation.Difference("CAPACITY_RELEASE", row.binId(), row.total(), amount));
            }
            expected.merge(row.binId(), row.total().subtract(amount), BigDecimal::add);
        }
        released.forEach((bin, amount) -> issues.add(
                new Reconciliation.Difference("CAPACITY_RELEASE", bin, BigDecimal.ZERO, amount)));
    }
}
