package com.minutemart.quickcommerce.catalog.internal.dto;

import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.catalog.api.UnitOfMeasure;
import com.minutemart.quickcommerce.catalog.internal.entity.ProductSku;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

@Builder
public record SkuResponse(
        UUID id,
        UUID productId,
        String skuCode,
        String name,
        BigDecimal packQuantity,
        UnitOfMeasure unitOfMeasure,
        BigDecimal netWeight,
        BigDecimal grossWeight,
        BigDecimal packLengthCm, BigDecimal packWidthCm, BigDecimal packHeightCm,
        Integer shelfLifeDays,
        StorageType storageType,
        boolean perishable,
        SkuStatus status,
        List<SkuImageResponse> images,
        List<SkuBarcodeResponse> barcodes,
        List<SkuAttributeResponse> attributes,
        Instant updatedAt) {

    public static SkuResponse from(ProductSku sku, List<SkuImageResponse> images) {
        return from(sku, images, List.of(), List.of());
    }

    public static SkuResponse from(
            ProductSku sku,
            List<SkuImageResponse> images,
            List<SkuBarcodeResponse> barcodes,
            List<SkuAttributeResponse> attributes) {
        return SkuResponse.builder()
                .id(sku.getId())
                .productId(sku.getProductId())
                .skuCode(sku.getSkuCode())
                .name(sku.getName())
                .packQuantity(sku.getPackQuantity())
                .unitOfMeasure(sku.getUnitOfMeasure())
                .netWeight(sku.getNetWeight())
                .grossWeight(sku.getGrossWeight())
                .packLengthCm(sku.getPackLengthCm())
                .packWidthCm(sku.getPackWidthCm())
                .packHeightCm(sku.getPackHeightCm())
                .shelfLifeDays(sku.getShelfLifeDays())
                .storageType(sku.getStorageType())
                .perishable(sku.isPerishable())
                .status(sku.getStatus())
                .images(images)
                .barcodes(barcodes)
                .attributes(attributes)
                .updatedAt(sku.getUpdatedAt())
                .build();
    }
}
