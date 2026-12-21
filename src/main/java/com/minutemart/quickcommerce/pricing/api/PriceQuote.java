package com.minutemart.quickcommerce.pricing.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record PriceQuote(
        UUID priceId,
        UUID storeId,
        UUID skuId,
        BigDecimal amount,
        String currency,
        Instant effectiveFrom,
        Instant effectiveUntil,
        long revision) {
}
