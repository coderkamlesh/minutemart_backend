package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.store.api.StoreDemandApi;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class IncomingStock {
    private final NamedParameterJdbcTemplate db;

    record Supply(Map<UUID, Long> incoming, Set<UUID> outstanding) {}
    private record Progress(UUID itemId, UUID skuId, long committed, long incoming) {}

    Supply calculate(UUID store, List<StoreDemandApi.Demand> demand) {
        var totals = new HashMap<UUID, Long>();
        var committed = new HashMap<UUID, Long>();
        var pending = new HashSet<UUID>();
        var lines = db.query("""
                SELECT l.request_item_id item_id,l.sku_id,
                       sum(a.quantity) committed,
                       sum(CASE WHEN b.expiry_date < :today THEN 0
                                WHEN a.status='RESERVED' THEN a.quantity
                                ELSE di.quantity-di.received_quantity-di.shortage_quantity+
                                    coalesce((SELECT sum(i.accepted_quantity-i.allocated_quantity)
                                        FROM inventory.transfer_receipt_item i WHERE i.dispatch_item_id=di.id),0)
                           END) incoming
                FROM inventory.stock_transfer t JOIN inventory.stock_transfer_item l ON l.transfer_id=t.id
                JOIN inventory.stock_transfer_allocation a ON a.transfer_item_id=l.id
                JOIN inventory.stock s ON s.id=a.stock_id JOIN inventory.inventory_batch b ON b.id=s.batch_id
                LEFT JOIN inventory.transfer_dispatch_item di ON di.allocation_id=a.id
                WHERE t.store_id=:store AND a.status IN ('RESERVED','DISPATCHED')
                GROUP BY l.request_item_id,l.sku_id
                """,
                new MapSqlParameterSource("today", InventoryDates.today())
                        .addValue("store", store),
                new DataClassRowMapper<>(Progress.class));
        for (var line : lines) {
            totals.merge(line.skuId(), line.incoming(), Math::addExact);
            committed.put(line.itemId(), line.committed());
        }
        for (var row : demand) {
            if (row.approvedQuantity() == null || committed.getOrDefault(row.itemId(), 0L) < row.approvedQuantity()) {
                pending.add(row.skuId());
            }
        }
        return new Supply(Map.copyOf(totals), Set.copyOf(pending));
    }
}
