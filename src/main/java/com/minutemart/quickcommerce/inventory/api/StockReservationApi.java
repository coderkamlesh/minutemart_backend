package com.minutemart.quickcommerce.inventory.api;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Order-scoped holds. Confirmation retains physical stock until cancellation or fulfillment. */
public interface StockReservationApi {
    enum Status { ACTIVE, CONFIRMED, RELEASED, EXPIRED, CONSUMED }
    record Line(UUID skuId, long quantity) {}
    record ReserveStockCommand(UUID orderId, UUID storeId, String idempotencyKey, List<Line> lines) {
        public ReserveStockCommand {
            Objects.requireNonNull(orderId);
            Objects.requireNonNull(storeId);
            lines = List.copyOf(lines);
            if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 100
                    || lines.isEmpty() || lines.size() > 500
                    || lines.stream().anyMatch(line -> line.skuId() == null || line.quantity() <= 0)
                    || lines.stream().map(Line::skuId).distinct().count() != lines.size()) {
                throw new IllegalArgumentException("Invalid order reservation");
            }
        }
    }
    record ConfirmReservationCommand(UUID orderId, UUID reservationId) {}
    record ReleaseReservationCommand(UUID orderId, UUID reservationId, String reason) {}
    record ReservationResult(UUID id, UUID orderId, UUID storeId, Status status, Instant expiresAt) {}

    ReservationResult reserve(ReserveStockCommand command);
    ReservationResult confirm(ConfirmReservationCommand command);
    ReservationResult release(ReleaseReservationCommand command);
    Optional<ReservationResult> getByOrderId(UUID orderId);
}
