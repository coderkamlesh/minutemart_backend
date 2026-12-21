package com.minutemart.quickcommerce.fulfillment.events;

import java.util.UUID;

/** The sealed package remains in store custody. Package ID is the deduplication key. */
public record PackageReady(UUID packageId, UUID orderId, UUID storeId, long totalPacks) {}
