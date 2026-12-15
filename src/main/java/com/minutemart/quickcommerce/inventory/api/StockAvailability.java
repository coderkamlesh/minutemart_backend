package com.minutemart.quickcommerce.inventory.api;

import java.util.UUID;

/** Available catalog packs at one location. This snapshot is not a reservation. */
public record StockAvailability(UUID skuId, long availableQuantity) {}
