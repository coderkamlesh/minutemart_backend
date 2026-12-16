package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.api.OrderConsumptionApi.Removal;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.support.DataAccessUtils;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class OrderConsumptionRepository {
    private final NamedParameterJdbcTemplate db;

    @Builder
    public record Hold(String status, long version, UUID pickTaskId, UUID removalOperationId, UUID consumedBy) {
        public boolean matches(Removal removal) {
            return removal.taskId().equals(pickTaskId) && removal.operationId().equals(removalOperationId)
                    && removal.actorId().equals(consumedBy);
        }
    }

    public record Lot(UUID allocationId, UUID stockId, long quantity, BigDecimal packVolumeM3) {}

    public Optional<Hold> lock(Removal removal) {
        return DataAccessUtils.optionalResult(db.query("""
                SELECT status, version, pick_task_id, removal_operation_id, consumed_by
                FROM inventory.stock_reservation
                WHERE id=:id AND order_id=:orderId AND store_id=:store FOR UPDATE
                """, Map.of("id", removal.reservationId(), "orderId", removal.orderId(), "store", removal.storeId()),
                new DataClassRowMapper<>(Hold.class)));
    }

    public List<Lot> lots(UUID reservationId) {
        return db.query("""
                SELECT a.id AS allocation_id, a.stock_id, a.quantity, b.pack_volume_m3
                FROM inventory.stock_reservation_allocation a
                JOIN inventory.stock_reservation_item i ON i.id=a.reservation_item_id
                JOIN inventory.stock s ON s.id=a.stock_id
                JOIN inventory.inventory_batch b ON b.id=s.batch_id
                WHERE i.reservation_id=:reservation
                ORDER BY a.stock_id, a.id
                """, Map.of("reservation", reservationId), new DataClassRowMapper<>(Lot.class));
    }

    public void complete(Removal removal, long version) {
        int changed = db.update("""
                UPDATE inventory.stock_reservation
                SET status='CONSUMED', version=version+1, consumed_at=clock_timestamp(),
                    consumed_by=:actor, pick_task_id=:task, removal_operation_id=:operation
                WHERE id=:id AND version=:version AND status='CONFIRMED'
                """, Map.of("id", removal.reservationId(), "actor", removal.actorId(), "task", removal.taskId(),
                "operation", removal.operationId(), "version", version));
        if (changed != 1) {
            throw new IllegalStateException("Reservation changed during removal");
        }
        db.update("""
                INSERT INTO inventory.stock_reservation_history(id,reservation_id,version,action)
                VALUES (:history,:reservation,:version,'CONSUMED')
                """, Map.of("history", UUID.randomUUID(), "reservation", removal.reservationId(), "version", version + 1));
    }
}
