package com.minutemart.quickcommerce.delivery.internal.repository;

import com.minutemart.quickcommerce.delivery.internal.dto.TripProgress;
import com.minutemart.quickcommerce.delivery.internal.dto.TripReceipt;
import com.minutemart.quickcommerce.delivery.internal.enums.TripAction;
import com.minutemart.quickcommerce.delivery.internal.enums.TripErrorCode;
import com.minutemart.quickcommerce.delivery.internal.enums.TripFailureReason;
import com.minutemart.quickcommerce.delivery.internal.enums.TripStatus;
import com.minutemart.quickcommerce.delivery.internal.exception.TripException;
import com.minutemart.quickcommerce.delivery.internal.repository.TripRouteQuery.Route;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class TripOperations {
    public record Request(UUID operationId, TripAction action, TripFailureReason reason, byte[] proofHash) {
        public Request {
            proofHash = proofHash == null ? null : proofHash.clone();
        }

        @Override
        public byte[] proofHash() {
            return proofHash == null ? null : proofHash.clone();
        }
    }

    private final NamedParameterJdbcTemplate db;

    public Optional<TripReceipt> replay(Route route, Request request) {
        return db.query("""
                SELECT package_id, actor_id, action, outcome, occurred_at, proof_hash, failure_reason, attempt_number
                FROM delivery.trip_operation WHERE operation_id = :operation
                """, Map.of("operation", request.operationId()), (rs, row) -> {
            if (!route.packageId().equals(rs.getObject("package_id", UUID.class))
                    || !route.accountId().equals(rs.getObject("actor_id", UUID.class))
                    || !request.action().name().equals(rs.getString("action"))
                    || !Objects.equals(reason(request), rs.getString("failure_reason"))
                    || !Arrays.equals(request.proofHash(), rs.getBytes("proof_hash"))) {
                throw conflict();
            }
            return TripReceipt.builder().operationId(request.operationId()).assignmentId(route.assignmentId())
                    .status(TripStatus.valueOf(rs.getString("outcome"))).occurredAt(rs.getTimestamp("occurred_at").toInstant())
                    .attemptNumber(rs.getInt("attempt_number")).reason(request.reason()).build();
        }).stream().findFirst();
    }

    public TripReceipt record(Route route, Request request, TripProgress progress, Instant now) {
        var params = new HashMap<String, Object>();
        params.put("operation", request.operationId());
        params.put("action", request.action().name());
        params.put("attempt", progress.attemptNumber());
        params.put("reason", reason(request));
        params.put("package", route.packageId());
        params.put("actor", route.accountId());
        params.put("outcome", progress.status().name());
        params.put("occurred", Timestamp.from(now));
        params.put("proof", request.proofHash());
        int count = db.update("""
                INSERT INTO delivery.trip_operation
                    (operation_id, package_id, actor_id, outcome, occurred_at, proof_hash,
                     action, attempt_number, failure_reason)
                VALUES (:operation, :package, :actor, :outcome, :occurred, :proof, :action, :attempt, :reason)
                ON CONFLICT (operation_id) DO NOTHING
                """, params);
        if (count != 1) {
            throw conflict();
        }
        return TripReceipt.builder().operationId(request.operationId()).assignmentId(route.assignmentId())
                .status(progress.status()).occurredAt(now).attemptNumber(progress.attemptNumber())
                .reason(request.reason()).build();
    }

    public TripReceipt recordReturn(UUID packageId, UUID assignmentId, UUID operationId, UUID keeperId,
            int attemptNumber, Instant now) {
        var replay = db.query("""
                SELECT package_id, actor_id, outcome, occurred_at, attempt_number
                FROM delivery.trip_operation WHERE operation_id = :operation
                """, Map.of("operation", operationId), (rs, row) -> {
            if (!packageId.equals(rs.getObject("package_id", UUID.class))
                    || !keeperId.equals(rs.getObject("actor_id", UUID.class))) {
                throw conflict();
            }
            return TripReceipt.builder().operationId(operationId).assignmentId(assignmentId)
                    .status(TripStatus.valueOf(rs.getString("outcome")))
                    .occurredAt(rs.getTimestamp("occurred_at").toInstant())
                    .attemptNumber(rs.getInt("attempt_number")).build();
        }).stream().findFirst();
        if (replay.isPresent()) {
            return replay.get();
        }
        int count = db.update("""
                INSERT INTO delivery.trip_operation
                    (operation_id, package_id, actor_id, outcome, occurred_at, proof_hash,
                     action, attempt_number, failure_reason)
                VALUES (:operation, :package, :actor, 'RETURNED', :occurred, NULL, 'RETURN', :attempt, NULL)
                ON CONFLICT (operation_id) DO NOTHING
                """, Map.of("operation", operationId, "package", packageId, "actor", keeperId,
                "occurred", Timestamp.from(now), "attempt", attemptNumber));
        if (count != 1) {
            throw conflict();
        }
        return TripReceipt.builder().operationId(operationId).assignmentId(assignmentId)
                .status(TripStatus.RETURNED).occurredAt(now).attemptNumber(attemptNumber).build();
    }

    private String reason(Request request) {
        return request.reason() == null ? null : request.reason().name();
    }

    private TripException conflict() {
        return new TripException(HttpStatus.CONFLICT, TripErrorCode.TRIP_OPERATION_CONFLICT);
    }
}
