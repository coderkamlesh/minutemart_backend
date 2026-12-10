package com.minutemart.quickcommerce.catalog.internal.dto;

import com.minutemart.quickcommerce.catalog.internal.entity.Product;
import com.minutemart.quickcommerce.catalog.internal.enums.ProductStatus;
import com.minutemart.quickcommerce.catalog.internal.enums.ProductType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

@Builder
public record ProductResponse(
        UUID id,
        UUID categoryId,
        UUID brandId,
        String name,
        String slug,
        String description,
        ProductType productType,
        String manufacturer,
        String countryOfOrigin,
        UUID taxCategoryId,
        ProductStatus status,
        ProductComplianceResponse compliance,
        List<SkuResponse> skus,
        Instant createdAt,
        Instant updatedAt) {

    public static ProductResponse from(Product product, List<SkuResponse> skus) {
        return from(product, null, skus);
    }

    public static ProductResponse from(
            Product product,
            ProductComplianceResponse compliance,
            List<SkuResponse> skus) {
        return ProductResponse.builder()
                .id(product.getId())
                .categoryId(product.getCategoryId())
                .brandId(product.getBrandId())
                .name(product.getName())
                .slug(product.getSlug())
                .description(product.getDescription())
                .productType(product.getProductType())
                .manufacturer(product.getManufacturer())
                .countryOfOrigin(product.getCountryOfOrigin())
                .taxCategoryId(product.getTaxCategoryId())
                .status(product.getStatus())
                .compliance(compliance)
                .skus(skus)
                .createdAt(product.getCreatedAt())
                .updatedAt(product.getUpdatedAt())
                .build();
    }
}
