package com.minutemart.quickcommerce.delivery.internal.repository;

import com.minutemart.quickcommerce.delivery.internal.dto.PickupAssignment;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class PickupRepository {
    private static final String PARTNER_ASSIGNMENTS = """
            SELECT a.assignment_id, a.package_id, i.store_id, i.total_packs
            FROM delivery.assignment a
            JOIN delivery.package_intake i ON i.package_id = a.package_id
            JOIN delivery.partner p ON p.id = a.partner_id AND p.store_id = i.store_id
            WHERE p.account_id = :account AND p.status = 'ACTIVE'
            """;

    private final NamedParameterJdbcTemplate db;

    public List<PickupAssignment> list(UUID account) {
        return db.query(PARTNER_ASSIGNMENTS + " ORDER BY a.assigned_at, a.package_id",
                Map.of("account", account), this::assignment);
    }

    public Optional<PickupAssignment> assigned(UUID account, UUID assignmentId) {
        return db.query(PARTNER_ASSIGNMENTS + " AND a.assignment_id = :id",
                Map.of("account", account, "id", assignmentId), this::assignment).stream().findFirst();
    }

    public void replaceProof(UUID assignmentId, byte[] hash, Instant expiresAt) {
        db.update("""
                INSERT INTO delivery.pickup_proof (assignment_id, proof_hash, expires_at)
                VALUES (:id, :hash, :expires)
                ON CONFLICT (assignment_id) DO UPDATE SET
                    proof_hash = EXCLUDED.proof_hash, expires_at = EXCLUDED.expires_at
                """, Map.of("id", assignmentId, "hash", hash, "expires", Timestamp.from(expiresAt)));
    }

    public Optional<Instant> matchingExpiry(UUID assignmentId, byte[] hash) {
        return db.query("""
                SELECT expires_at FROM delivery.pickup_proof
                WHERE assignment_id = :id AND proof_hash = :hash
                """, Map.of("id", assignmentId, "hash", hash),
                (rs, row) -> rs.getTimestamp("expires_at").toInstant()).stream().findFirst();
    }

    private PickupAssignment assignment(ResultSet rs, int row) throws SQLException {
        return new PickupAssignment(rs.getObject("assignment_id", UUID.class),
                rs.getObject("package_id", UUID.class), rs.getObject("store_id", UUID.class),
                rs.getLong("total_packs"));
    }
}
