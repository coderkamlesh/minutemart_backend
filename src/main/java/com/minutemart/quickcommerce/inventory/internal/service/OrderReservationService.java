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
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OrderReservationService implements StockReservationApi {
    private final JdbcClient db;
    private final OrderAllocations allocations;

    private record Hold(UUID id, UUID orderId, UUID storeId, String status, OffsetDateTime expiresAt,
                        String requestHash, String idempotencyKey, long version) {
        ReservationResult result() {
            return new ReservationResult(id, orderId, storeId, Status.valueOf(status), expiresAt.toInstant());
        }
    }

    private static final String LOOKUP = """
            SELECT id,order_id,store_id,status,expires_at,request_hash,idempotency_key,version
            FROM inventory.stock_reservation WHERE order_id=? FOR UPDATE
            """;

    @Override
    public ReservationResult reserve(ReserveStockCommand command) {
        var hash = TransferRequestHash.digest(command.lines().stream().sorted(Comparator.comparing(Line::skuId)).toList().toString());
        var id = UUID.randomUUID();
        int created = db.sql("""
                INSERT INTO inventory.stock_reservation
                    (id,order_id,store_id,idempotency_key,request_hash,status,created_at,expires_at)
                VALUES (?,?,?,?,?,'ACTIVE',statement_timestamp(),statement_timestamp()+interval '15 minutes')
                ON CONFLICT DO NOTHING
                """).params(id, command.orderId(), command.storeId(), command.idempotencyKey(), hash).update();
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
            case RELEASED -> throw conflict();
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
        };
    }

    public Optional<ReservationResult> getByOrderId(UUID orderId) {
        return find(orderId).map(this::expireIfDue).map(Hold::result);
    }

    private Optional<Hold> find(UUID orderId) {
        return db.sql(LOOKUP).param(orderId).query(Hold.class).optional();
    }

    private Hold locked(UUID order, UUID id) {
        var row = find(order).filter(hold -> hold.id().equals(id)).orElseThrow(OrderReservationService::conflict);
        return expireIfDue(row);
    }

    private Hold expireIfDue(Hold row) {
        if (!row.status().equals("ACTIVE")) {
            return row;
        }
        boolean due = db.sql("SELECT clock_timestamp() >= ?")
                .param(row.expiresAt()).query(Boolean.class).single();
        if (due || allocations.expired(row.id())) {
            return change(row, Status.EXPIRED, "Hold deadline or batch expiry");
        }
        return row;
    }

    private Hold change(Hold row, Status target, String reason) {
        if (target != Status.CONFIRMED) {
            allocations.release(row.id(), row.storeId());
        }
        db.sql("""
                UPDATE inventory.stock_reservation SET status=?,version=version+1,
                  confirmed_at=CASE WHEN ?='CONFIRMED' THEN clock_timestamp() ELSE confirmed_at END,
                  released_at=CASE WHEN ?='CONFIRMED' THEN NULL ELSE clock_timestamp() END WHERE id=?
                """).params(target.name(), target.name(), target.name(), row.id()).update();
        history(row.id(), row.version() + 1, target, reason);
        return find(row.orderId()).orElseThrow();
    }

    private void history(UUID id, long version, Status action, String reason) {
        db.sql("""
                INSERT INTO inventory.stock_reservation_history(id,reservation_id,version,action,reason) VALUES (?,?,?,?,?)
                """).params(UUID.randomUUID(), id, version, action.name(), reason).update();
    }

    private static TransferException conflict() {
        return new TransferException(TransferError.RESERVATION_CONFLICT);
    }
}
