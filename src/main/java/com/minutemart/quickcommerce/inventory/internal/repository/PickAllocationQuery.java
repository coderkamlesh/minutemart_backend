package com.minutemart.quickcommerce.inventory.internal.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class PickAllocationQuery {
    private final NamedParameterJdbcTemplate db;

    @Builder
    public record Row(UUID allocationId, UUID skuId, UUID batchId, String batchNumber, UUID binId,
                      long reservedPacks, LocalDate expiryDate, boolean usable) {}

    public List<Row> confirmed(UUID store, UUID order, UUID reservation) {
        return db.query("""
                SELECT a.id AS allocation_id, i.sku_id, s.batch_id, b.batch_number, s.bin_id,
                       a.quantity AS reserved_packs, b.expiry_date,
                       (s.sku_id = i.sku_id AND l.location_type = 'STORE' AND l.reference_id = r.store_id
                        AND l.status = 'ACTIVE' AND b.status = 'ACTIVE'
                        AND s.reserved_quantity >= a.quantity
                        AND s.on_hand_quantity - s.blocked_quantity >= s.reserved_quantity) AS usable
                FROM inventory.stock_reservation r
                JOIN inventory.stock_reservation_item i ON i.reservation_id = r.id
                JOIN inventory.stock_reservation_allocation a ON a.reservation_item_id = i.id
                JOIN inventory.stock s ON s.id = a.stock_id
                JOIN inventory.stock_location l ON l.id = s.stock_location_id
                JOIN inventory.inventory_batch b ON b.id = s.batch_id
                WHERE r.id = :reservation AND r.order_id = :orderId AND r.store_id = :store
                  AND r.status = 'CONFIRMED'
                  AND NOT EXISTS (
                      SELECT 1 FROM inventory.stock_reservation_item item
                      WHERE item.reservation_id = r.id AND item.requested_quantity <> (
                          SELECT coalesce(sum(part.quantity), 0)
                          FROM inventory.stock_reservation_allocation part WHERE part.reservation_item_id = item.id))
                ORDER BY s.bin_id, i.sku_id, b.expiry_date, a.id
                FOR SHARE OF r, s, b
                """, Map.of("store", store, "orderId", order, "reservation", reservation),
                new DataClassRowMapper<>(Row.class));
    }
}
