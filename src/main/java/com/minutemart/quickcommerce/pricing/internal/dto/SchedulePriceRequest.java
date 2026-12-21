package com.minutemart.quickcommerce.pricing.internal.dto;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SchedulePriceRequest(
        @NotNull UUID storeId,
        @NotNull UUID skuId,
        @NotNull BigDecimal amount,
        @NotNull Instant effectiveFrom,
        Instant effectiveUntil) {
}
