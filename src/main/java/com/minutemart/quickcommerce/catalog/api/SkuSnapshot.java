package com.minutemart.quickcommerce.catalog.api;

import java.math.BigDecimal;
import java.util.UUID;
import lombok.Builder;

@Builder
public record SkuSnapshot(
        UUID id,
        UUID productId,
        UUID categoryId,
        UUID brandId,
        String skuCode,
        String name,
        String productName,
        BigDecimal packQuantity,
        UnitOfMeasure unitOfMeasure,
        StorageType storageType,
        boolean perishable,
        SkuStatus status,
        String primaryImageUrl) {
}
