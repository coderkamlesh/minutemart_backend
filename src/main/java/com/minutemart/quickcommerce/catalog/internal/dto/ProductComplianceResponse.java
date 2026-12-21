package com.minutemart.quickcommerce.catalog.internal.dto;

import com.minutemart.quickcommerce.catalog.internal.entity.ProductCompliance;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import lombok.Builder;

@Builder
public record ProductComplianceResponse(
        UUID productId,
        String licenseNumber,
        String ingredients,
        String allergens,
        Map<String, String> nutritionalInformation,
        String storageInstructions,
        String warnings,
        Instant updatedAt) {

    public static ProductComplianceResponse from(ProductCompliance compliance) {
        return ProductComplianceResponse.builder()
                .productId(compliance.getProductId())
                .licenseNumber(compliance.getLicenseNumber())
                .ingredients(compliance.getIngredients())
                .allergens(compliance.getAllergens())
                .nutritionalInformation(compliance.getNutritionalInformation())
                .storageInstructions(compliance.getStorageInstructions())
                .warnings(compliance.getWarnings())
                .updatedAt(compliance.getUpdatedAt())
                .build();
    }
}
