package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.api.StockReservationApi;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.support.DataAccessUtils;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OrderReservationService implements StockReservationApi {
    private final NamedParameterJdbcTemplate db;
    private final OrderAllocations allocations;

    private record Hold(UUID id, UUID orderId, UUID storeId, String status, OffsetDateTime expiresAt,
                        String requestHash, String idempotencyKey, long version) {
        ReservationResult result() {
            return new ReservationResult(id, orderId, storeId, Status.valueOf(status), expiresAt.toInstant());
        }
    }

    private static final String LOOKUP = """
            SELECT id,order_id,store_id,status,expires_at,request_hash,idempotency_key,version
            FROM inventory.stock_reservation WHERE order_id=:orderId FOR UPDATE
            """;

    @Override
    public ReservationResult reserve(ReserveStockCommand command) {
        var hash = TransferRequestHash.digest(command.lines().stream().sorted(Comparator.comparing(Line::skuId)).toList().toString());
        var id = UUID.randomUUID();
        int created = db.update("""
                INSERT INTO inventory.stock_reservation
                    (id,order_id,store_id,idempotency_key,request_hash,status,created_at,expires_at)
                VALUES (:id,:orderId,:store,:key,:hash,'ACTIVE',statement_timestamp(),statement_timestamp()+interval '15 minutes')
                ON CONFLICT DO NOTHING
                """,
                new MapSqlParameterSource("id", id)
                        .addValue("orderId", command.orderId())
                        .addValue("store", command.storeId())
                        .addValue("key", command.idempotencyKey())
                        .addValue("hash", hash));
        var row = find(command.orderId()).orElseThrow(OrderReservationService::conflict);
        if (!row.requestHash().equals(hash) || !row.storeId().equals(command.storeId())
                || !row.idempotencyKey().equals(command.idempotencyKey())) {
            throw conflict();
        }
        if (created == 1) {
            allocations.allocate(id, command);
            history(id, 0, Status.ACTIVE, null);
        }
        return expireIfDue(row).result();
    }

    @Override
    public ReservationResult confirm(ConfirmReservationCommand command) {
        var row = locked(command.orderId(), command.reservationId());
        return switch (Status.valueOf(row.status())) {
            case ACTIVE -> change(row, Status.CONFIRMED, null).result();
            case CONFIRMED, EXPIRED -> row.result();
            case RELEASED, CONSUMED -> throw conflict();
        };
    }

    @Override
    public ReservationResult release(ReleaseReservationCommand command) {
        if (command.reason() == null || command.reason().isBlank() || command.reason().length() > 500) {
            throw new IllegalArgumentException("A release reason is required");
        }
        var row = locked(command.orderId(), command.reservationId());
        return switch (Status.valueOf(row.status())) {
            case ACTIVE, CONFIRMED -> change(row, Status.RELEASED, command.reason()).result();
            case RELEASED, EXPIRED -> row.result();
            case CONSUMED -> throw conflict();
        };
    }

    public Optional<ReservationResult> getByOrderId(UUID orderId) {
        return find(orderId).map(this::expireIfDue).map(Hold::result);
    }

    private Optional<Hold> find(UUID orderId) {
        return DataAccessUtils.optionalResult(db.query(LOOKUP,
                new MapSqlParameterSource("orderId", orderId),
                new DataClassRowMapper<>(Hold.class)));
    }

    private Hold locked(UUID order, UUID id) {
        var row = find(order).filter(hold -> hold.id().equals(id)).orElseThrow(OrderReservationService::conflict);
        return expireIfDue(row);
    }

    private Hold expireIfDue(Hold row) {
        if (!row.status().equals("ACTIVE")) {
            return row;
        }
        boolean due = db.queryForObject("SELECT clock_timestamp() >= :expiresAt",
                new MapSqlParameterSource("expiresAt", row.expiresAt()), Boolean.class);
        if (due || allocations.expired(row.id())) {
            return change(row, Status.EXPIRED, "Hold deadline or batch expiry");
        }
        return row;
    }

    private Hold change(Hold row, Status target, String reason) {
        if (target != Status.CONFIRMED) {
            allocations.release(row.id(), row.storeId());
        }
        db.update("""
                UPDATE inventory.stock_reservation SET status=:status,version=version+1,
                  confirmed_at=CASE WHEN :status='CONFIRMED' THEN clock_timestamp() ELSE confirmed_at END,
                  released_at=CASE WHEN :status='CONFIRMED' THEN NULL ELSE clock_timestamp() END WHERE id=:id
                """,
                new MapSqlParameterSource("status", target.name())
                        .addValue("id", row.id()));
        history(row.id(), row.version() + 1, target, reason);
        return find(row.orderId()).orElseThrow();
    }

    private void history(UUID id, long version, Status action, String reason) {
        db.update("""
                INSERT INTO inventory.stock_reservation_history(id,reservation_id,version,action,reason) VALUES (:historyId,:id,:version,:action,:reason)
                """,
                new MapSqlParameterSource("historyId", UUID.randomUUID())
                        .addValue("id", id)
                        .addValue("version", version)
                        .addValue("action", action.name())
                        .addValue("reason", reason));
    }

    private static TransferException conflict() {
        return new TransferException(TransferError.RESERVATION_CONFLICT);
    }
}
