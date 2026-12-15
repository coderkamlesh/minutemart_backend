package com.minutemart.quickcommerce.pricing.api;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Read-only effective consumer prices per store and catalog SKU. Missing entries mean unavailable. */
public interface PricingApi {

    Map<UUID, PriceQuote> findEffectivePrices(UUID storeId, Set<UUID> skuIds, Instant asOf);
}
