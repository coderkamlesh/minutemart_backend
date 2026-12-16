package com.minutemart.quickcommerce.delivery.internal.repository;

import com.minutemart.quickcommerce.delivery.internal.dto.AssignmentReceipt;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AssignmentRepository {
    private final NamedParameterJdbcTemplate db;

    public Optional<UUID> lockIntake(UUID storeId, UUID packageId) {
        return db.query("""
                SELECT order_id FROM delivery.package_intake
                WHERE package_id = :packageId AND store_id = :storeId
                FOR UPDATE
                """, Map.of("packageId", packageId, "storeId", storeId),
                (rs, row) -> rs.getObject("order_id", UUID.class)).stream().findFirst();
    }

    public Optional<AssignmentReceipt> current(UUID storeId, UUID packageId) {
        return db.query("""
                SELECT h.* FROM delivery.assignment a
                JOIN delivery.package_intake i ON i.package_id = a.package_id
                JOIN delivery.assignment_history h ON h.assignment_id = a.assignment_id
                WHERE i.store_id = :storeId AND a.package_id = :packageId
                """, Map.of("storeId", storeId, "packageId", packageId),
                this::receipt).stream().findFirst();
    }

    public Optional<AssignmentReceipt> byOperation(UUID operationId) {
        return db.query("""
                SELECT * FROM delivery.assignment_history WHERE operation_id = :operationId
                """, Map.of("operationId", operationId), this::receipt).stream().findFirst();
    }

    public boolean append(UUID packageId, UUID partnerId, UUID operationId, UUID actor, long version) {
        // A competing package may claim this operation ID while we hold our own intake lock.
        int changed = db.update("""
                WITH receipt AS (
                    INSERT INTO delivery.assignment_history
                        (assignment_id, operation_id, package_id, partner_id, assigned_by, assigned_at, version)
                    VALUES (:id, :operationId, :packageId, :partnerId, :actor, clock_timestamp(), :version)
                    ON CONFLICT (operation_id) DO NOTHING
                    RETURNING package_id, assignment_id, partner_id, assigned_by, assigned_at, version
                )
                INSERT INTO delivery.assignment
                    (package_id, assignment_id, partner_id, assigned_by, assigned_at, version)
                SELECT package_id, assignment_id, partner_id, assigned_by, assigned_at, version FROM receipt
                ON CONFLICT (package_id) DO UPDATE SET
                    assignment_id = EXCLUDED.assignment_id, partner_id = EXCLUDED.partner_id,
                    assigned_by = EXCLUDED.assigned_by, assigned_at = EXCLUDED.assigned_at,
                    version = EXCLUDED.version
                """, Map.of("id", UUID.randomUUID(), "operationId", operationId, "packageId", packageId,
                "partnerId", partnerId, "actor", actor, "version", version));
        return changed == 1;
    }

    private AssignmentReceipt receipt(ResultSet rs, int row) throws SQLException {
        return AssignmentReceipt.builder()
                .assignmentId(rs.getObject("assignment_id", UUID.class))
                .operationId(rs.getObject("operation_id", UUID.class))
                .packageId(rs.getObject("package_id", UUID.class))
                .partnerId(rs.getObject("partner_id", UUID.class))
                .assignedBy(rs.getObject("assigned_by", UUID.class))
                .assignedAt(rs.getTimestamp("assigned_at").toInstant())
                .version(rs.getLong("version"))
                .build();
    }
}
