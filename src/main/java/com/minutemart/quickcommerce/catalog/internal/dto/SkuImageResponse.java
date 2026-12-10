package com.minutemart.quickcommerce.catalog.internal.dto;

import com.minutemart.quickcommerce.catalog.internal.entity.SkuImage;
import java.util.UUID;
import lombok.Builder;

@Builder
public record SkuImageResponse(
        UUID id,
        String imageUrl,
        String altText,
        int displayOrder,
        boolean isPrimary) {

    public static SkuImageResponse from(SkuImage image) {
        return SkuImageResponse.builder()
                .id(image.getId())
                .imageUrl(image.getImageUrl())
                .altText(image.getAltText())
                .displayOrder(image.getDisplayOrder())
                .isPrimary(image.isPrimaryImage())
                .build();
    }
}
