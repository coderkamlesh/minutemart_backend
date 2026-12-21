package com.minutemart.quickcommerce.delivery.internal.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ReturnProofRepository {
    private final NamedParameterJdbcTemplate db;

    public void replaceProof(UUID assignmentId, byte[] hash, Instant expiresAt) {
        db.update("""
                INSERT INTO delivery.return_proof (assignment_id, proof_hash, expires_at)
                VALUES (:id, :hash, :expires)
                ON CONFLICT (assignment_id) DO UPDATE SET
                    proof_hash = EXCLUDED.proof_hash, expires_at = EXCLUDED.expires_at
                """, Map.of("id", assignmentId, "hash", hash, "expires", Timestamp.from(expiresAt)));
    }

    public Optional<Instant> matchingExpiry(UUID assignmentId, byte[] hash) {
        return db.query("""
                SELECT expires_at FROM delivery.return_proof
                WHERE assignment_id = :id AND proof_hash = :hash
                """, Map.of("id", assignmentId, "hash", hash),
                (rs, row) -> rs.getTimestamp("expires_at").toInstant()).stream().findFirst();
    }
}
