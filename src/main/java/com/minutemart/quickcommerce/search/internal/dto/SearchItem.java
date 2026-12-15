package com.minutemart.quickcommerce.search.internal.dto;

import com.minutemart.quickcommerce.catalog.api.UnitOfMeasure;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.Builder;

@Builder
public record SearchItem(
        UUID skuId,
        String skuName,
        String productName,
        String imageUrl,
        BigDecimal packQuantity,
        UnitOfMeasure unitOfMeasure,
        long availablePacks,
        BigDecimal basePrice,
        BigDecimal discount,
        BigDecimal netPrice,
        String currency,
        long priceRevision,
        UUID promotionId,
        Long promotionVersion) {
}
