package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.internal.dto.Reconciliation;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class BalanceChecks {
    private final NamedParameterJdbcTemplate db;

    public List<Reconciliation.Difference> differences(UUID location, LocalDate today) {
        return db.query("""
                SELECT * FROM (
                SELECT 'LEDGER' category,s.id resource_id,coalesce((SELECT sum(CASE WHEN m.movement_type IN ('PUTAWAY','TRANSFER_IN','ADJUSTMENT_IN')
                            THEN m.quantity ELSE -m.quantity END) FROM inventory.stock_movement m WHERE m.stock_id=s.id),0) expected_value,
                       s.on_hand_quantity actual_value
                FROM inventory.stock s
                WHERE s.stock_location_id=:location
                UNION ALL
                SELECT 'RESERVED' category,s.id resource_id,coalesce((SELECT sum(a.quantity) FROM inventory.stock_transfer_allocation a
                    WHERE a.stock_id=s.id AND a.status='RESERVED'),0)
                + coalesce((SELECT sum(a.quantity) FROM inventory.stock_reservation_allocation a
                    JOIN inventory.stock_reservation_item i ON i.id=a.reservation_item_id
                    JOIN inventory.stock_reservation r ON r.id=i.reservation_id
                    WHERE a.stock_id=s.id AND r.status IN ('ACTIVE','CONFIRMED')),0) expected_value,
                       s.reserved_quantity actual_value
                FROM inventory.stock s
                WHERE s.stock_location_id=:location
                UNION ALL
                SELECT 'ORDER_OUT' category,a.id resource_id,
                       CASE WHEN r.status='CONSUMED' THEN a.quantity ELSE 0 END expected_value,
                       coalesce(m.quantity,0) actual_value
                FROM inventory.stock_reservation_allocation a
                JOIN inventory.stock_reservation_item i ON i.id=a.reservation_item_id
                JOIN inventory.stock_reservation r ON r.id=i.reservation_id
                JOIN inventory.stock s ON s.id=a.stock_id
                LEFT JOIN inventory.stock_movement m ON m.reference_type='ORDER_ALLOCATION'
                    AND m.reference_id=a.id AND m.stock_id=a.stock_id AND m.movement_type='ORDER_OUT'
                WHERE s.stock_location_id=:location
                UNION ALL
                SELECT 'EXPIRED_FREE' category,s.id resource_id,0 expected_value,
                       s.on_hand_quantity-s.reserved_quantity-s.blocked_quantity actual_value
                FROM inventory.stock s JOIN inventory.inventory_batch b ON b.id=s.batch_id
                WHERE s.stock_location_id=:location AND b.expiry_date<:today
                UNION ALL
                SELECT 'ADJUSTMENT' category,a.id resource_id,abs(a.quantity_delta) expected_value,
                       coalesce(m.quantity,0) actual_value
                FROM inventory.stock_adjustment a LEFT JOIN inventory.stock_movement m
                    ON m.reference_id=a.id AND m.reference_type='STOCK_ADJUSTMENT' AND m.stock_id=a.stock_id
                    AND (m.movement_type='ADJUSTMENT_IN')=(a.quantity_delta>0)
                WHERE a.stock_location_id=:location AND a.status='APPROVED'
                UNION ALL
                SELECT 'DISPATCH' category,a.id resource_id,a.quantity expected_value,
                       coalesce(m.quantity,0) actual_value
                FROM inventory.stock_transfer_allocation a JOIN inventory.stock s ON s.id=a.stock_id
                LEFT JOIN inventory.transfer_dispatch_item di ON di.allocation_id=a.id AND di.quantity=a.quantity
                LEFT JOIN inventory.stock_movement m ON m.reference_type='TRANSFER_DISPATCH_ITEM'
                    AND m.reference_id=di.id AND m.stock_id=a.stock_id
                WHERE s.stock_location_id=:location AND a.status='DISPATCHED'
                UNION ALL
                SELECT 'PLACEMENT' category,p.id resource_id,p.quantity expected_value,
                       coalesce(m.quantity,0) actual_value
                FROM inventory.transfer_putaway_item p JOIN inventory.transfer_putaway h ON h.id=p.putaway_id
                JOIN inventory.stock_transfer t ON t.id=h.transfer_id
                JOIN inventory.transfer_receipt_item i ON i.id=p.receipt_item_id
                JOIN inventory.transfer_dispatch_item di ON di.id=i.dispatch_item_id
                JOIN inventory.stock_transfer_allocation a ON a.id=di.allocation_id
                JOIN inventory.stock src ON src.id=a.stock_id
                LEFT JOIN inventory.stock dest ON dest.stock_location_id=t.destination_location_id
                    AND dest.bin_id=p.bin_id AND dest.batch_id=src.batch_id
                LEFT JOIN inventory.stock_movement m ON m.reference_type='TRANSFER_PUTAWAY_ITEM'
                    AND m.reference_id=p.id AND m.stock_id=dest.id
                WHERE t.destination_location_id=:location
                UNION ALL
                SELECT 'PUTAWAY_PROGRESS' category,i.id resource_id,i.allocated_quantity expected_value,
                       coalesce((SELECT sum(p.quantity) FROM inventory.transfer_putaway_item p WHERE p.receipt_item_id=i.id),0) actual_value
                FROM inventory.transfer_receipt_item i JOIN inventory.transfer_receipt r ON r.id=i.receipt_id
                JOIN inventory.transfer_dispatch d ON d.id=r.dispatch_id JOIN inventory.stock_transfer t ON t.id=d.transfer_id
                WHERE t.destination_location_id=:location
                UNION ALL
                SELECT 'TRANSIT_RECEIVED' category,di.id resource_id,di.received_quantity expected_value,
                       coalesce((SELECT sum(i.accepted_quantity+i.damaged_quantity)
                 FROM inventory.transfer_receipt_item i 
                 WHERE i.dispatch_item_id=di.id),0) actual_value
                FROM inventory.transfer_dispatch_item di JOIN inventory.transfer_dispatch d ON d.id=di.dispatch_id
                JOIN inventory.stock_transfer t ON t.id=d.transfer_id
                WHERE t.destination_location_id=:location
                UNION ALL
                SELECT 'TRANSIT_DAMAGED' category,di.id resource_id,di.damaged_quantity expected_value,
                       coalesce((SELECT sum(i.damaged_quantity)
                 FROM inventory.transfer_receipt_item i 
                 WHERE i.dispatch_item_id=di.id),0) actual_value
                FROM inventory.transfer_dispatch_item di JOIN inventory.transfer_dispatch d ON d.id=di.dispatch_id
                JOIN inventory.stock_transfer t ON t.id=d.transfer_id
                WHERE t.destination_location_id=:location
                UNION ALL
                SELECT 'TRANSIT_SHORTAGE' category,di.id resource_id,di.shortage_quantity expected_value,
                       coalesce((SELECT sum(CASE WHEN x.resolution='REOPEN_TRANSIT' THEN 0 ELSE i.shortage_quantity END)
                 FROM inventory.transfer_receipt_item i LEFT JOIN inventory.transfer_discrepancy x ON x.receipt_item_id=i.id AND x.type='SHORTAGE'
                 WHERE i.dispatch_item_id=di.id),0) actual_value
                FROM inventory.transfer_dispatch_item di JOIN inventory.transfer_dispatch d ON d.id=di.dispatch_id
                JOIN inventory.stock_transfer t ON t.id=d.transfer_id
                WHERE t.destination_location_id=:location
                ) checks WHERE expected_value<>actual_value
                """,
                new MapSqlParameterSource("location", location)
                        .addValue("today", today),
                new DataClassRowMapper<>(Reconciliation.Difference.class));
    }
}
