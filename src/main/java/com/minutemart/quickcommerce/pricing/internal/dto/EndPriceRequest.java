package com.minutemart.quickcommerce.pricing.internal.dto;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record EndPriceRequest(@NotNull Instant effectiveUntil) {
}
