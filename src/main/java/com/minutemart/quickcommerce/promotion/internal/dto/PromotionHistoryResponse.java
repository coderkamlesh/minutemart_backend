package com.minutemart.quickcommerce.promotion.internal.dto;

import com.minutemart.quickcommerce.promotion.api.DiscountType;
import com.minutemart.quickcommerce.promotion.internal.entity.PromotionHistory;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionHistoryAction;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record PromotionHistoryResponse(
        UUID id,
        UUID promotionId,
        PromotionHistoryAction action,
        String name,
        DiscountType discountType,
        BigDecimal discountValue,
        BigDecimal maxDiscount,
        String currency,
        Instant effectiveFrom,
        Instant effectiveUntil,
        PromotionStatus status,
        UUID actorId,
        Instant recordedAt) {

    public static PromotionHistoryResponse from(PromotionHistory row) {
        return PromotionHistoryResponse.builder()
                .id(row.getId())
                .promotionId(row.getPromotionId())
                .action(row.getAction())
                .name(row.getName())
                .discountType(row.getDiscountType())
                .discountValue(row.getDiscountValue())
                .maxDiscount(row.getMaxDiscount())
                .currency(row.getCurrency())
                .effectiveFrom(row.getEffectiveFrom())
                .effectiveUntil(row.getEffectiveUntil())
                .status(row.getStatus())
                .actorId(row.getActorId())
                .recordedAt(row.getRecordedAt())
                .build();
    }
}
