package com.minutemart.quickcommerce.promotion.internal.dto;

import com.minutemart.quickcommerce.promotion.api.DiscountType;
import com.minutemart.quickcommerce.promotion.internal.entity.Promotion;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record PromotionResponse(
        UUID id,
        UUID storeId,
        UUID skuId,
        String name,
        DiscountType discountType,
        BigDecimal discountValue,
        BigDecimal maxDiscount,
        String currency,
        Instant effectiveFrom,
        Instant effectiveUntil,
        PromotionStatus status,
        UUID createdBy,
        UUID updatedBy,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    public static PromotionResponse from(Promotion row) {
        return PromotionResponse.builder()
                .id(row.getId())
                .storeId(row.getStoreId())
                .skuId(row.getSkuId())
                .name(row.getName())
                .discountType(row.getDiscountType())
                .discountValue(row.getDiscountValue())
                .maxDiscount(row.getMaxDiscount())
                .currency(row.getCurrency())
                .effectiveFrom(row.getEffectiveFrom())
                .effectiveUntil(row.getEffectiveUntil())
                .status(row.getStatus())
                .createdBy(row.getCreatedBy())
                .updatedBy(row.getUpdatedBy())
                .createdAt(row.getCreatedAt())
                .updatedAt(row.getUpdatedAt())
                .version(row.getVersion())
                .build();
    }
}
