package com.minutemart.quickcommerce.pricing.internal.dto;

import com.minutemart.quickcommerce.pricing.internal.entity.SkuPrice;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record PriceResponse(
        UUID id,
        UUID storeId,
        UUID skuId,
        long revision,
        BigDecimal amount,
        String currency,
        Instant effectiveFrom,
        Instant effectiveUntil,
        UUID createdBy,
        UUID updatedBy,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    public static PriceResponse from(SkuPrice row) {
        return PriceResponse.builder()
                .id(row.getId())
                .storeId(row.getStoreId())
                .skuId(row.getSkuId())
                .revision(row.getRevision())
                .amount(row.getAmount())
                .currency(row.getCurrency())
                .effectiveFrom(row.getEffectiveFrom())
                .effectiveUntil(row.getEffectiveUntil())
                .createdBy(row.getCreatedBy())
                .updatedBy(row.getUpdatedBy())
                .createdAt(row.getCreatedAt())
                .updatedAt(row.getUpdatedAt())
                .version(row.getVersion())
                .build();
    }
}
