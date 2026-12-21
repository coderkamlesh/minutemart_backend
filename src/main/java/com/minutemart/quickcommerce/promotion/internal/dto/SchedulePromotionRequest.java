package com.minutemart.quickcommerce.promotion.internal.dto;

import com.minutemart.quickcommerce.promotion.api.DiscountType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SchedulePromotionRequest(
        @NotNull UUID storeId,
        @NotNull UUID skuId,
        @NotBlank @Size(max = 120) String name,
        @NotNull DiscountType discountType,
        @NotNull BigDecimal discountValue,
        BigDecimal maxDiscount,
        @NotNull Instant effectiveFrom,
        Instant effectiveUntil) {
}
