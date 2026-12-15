package com.minutemart.quickcommerce.promotion.internal.dto;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record EndPromotionRequest(@NotNull Instant effectiveUntil) {
}
