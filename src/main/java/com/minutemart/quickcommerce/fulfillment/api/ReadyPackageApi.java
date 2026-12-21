package com.minutemart.quickcommerce.fulfillment.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Delivery intake can recheck events and recover packages sealed before listener registration. */
public interface ReadyPackageApi {
    record ReadyPackage(UUID packageId, UUID orderId, UUID storeId, long totalPacks) {}

    Optional<ReadyPackage> ready(UUID packageId);

    /** Up to 100 packages in ID order. Start with null and continue after the last ID until empty. */
    List<ReadyPackage> readyAfter(UUID cursor);
}
