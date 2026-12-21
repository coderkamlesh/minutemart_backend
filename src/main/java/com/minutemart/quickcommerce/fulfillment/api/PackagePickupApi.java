package com.minutemart.quickcommerce.fulfillment.api;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.Builder;

/** Delivery verifies the keeper, current assignment and proof under lock before calling. */
public interface PackagePickupApi {
    @Builder
    record Handoff(UUID storeId, UUID packageId, UUID transferId, UUID assignmentId,
            UUID partnerId, UUID keeperId, String packageCode, Instant expiresAt) {}

    @Builder
    record Receipt(UUID transferId, UUID packageId, UUID assignmentId, UUID partnerId,
            UUID handedOverBy, Instant pickedUpAt) {}

    Optional<Receipt> completed(UUID storeId, UUID packageId);

    Optional<Receipt> replay(Handoff command);

    Receipt transfer(Handoff command);
}
