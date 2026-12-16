package com.minutemart.quickcommerce.fulfillment.api;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.Builder;

/** Delivery verifies the keeper, current assignment and return proof under lock before calling. */
public interface PackageReturnApi {
    @Builder
    record Handoff(UUID storeId, UUID packageId, UUID operationId, UUID assignmentId,
            UUID partnerId, UUID keeperId, Instant expiresAt) {}

    @Builder
    record Receipt(UUID packageId, UUID orderId, UUID storeId, UUID operationId,
            UUID assignmentId, UUID partnerId, UUID receivedBy, Instant receivedAt) {}

    Optional<Receipt> replay(Handoff command);

    Receipt receive(Handoff command);
}
