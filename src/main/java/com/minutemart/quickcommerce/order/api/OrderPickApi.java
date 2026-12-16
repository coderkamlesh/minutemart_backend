package com.minutemart.quickcommerce.order.api;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderPickApi {
    record PickSource(UUID orderId, UUID storeId, UUID reservationId, Instant deadline) {}

    enum ClaimResult { GRANTED, REJECTED }

    Optional<PickSource> confirmed(UUID orderId);

    /** First page uses a null cursor. Continue with the last order ID until an empty page. */
    List<PickSource> confirmedAfter(UUID cursor);

    ClaimResult claimPick(UUID orderId, UUID storeId, UUID reservationId, UUID taskId, UUID accountId);
}
