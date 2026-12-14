package com.minutemart.quickcommerce.catalog.internal.dto;

import com.minutemart.quickcommerce.catalog.internal.entity.SkuImage;
import com.minutemart.quickcommerce.shared.media.MediaUrlResolver;
import java.util.UUID;
import lombok.Builder;

@Builder
public record SkuImageResponse(
        UUID id,
        String imageUrl,
        String altText,
        int displayOrder,
        boolean isPrimary) {

    public static SkuImageResponse from(SkuImage image, MediaUrlResolver urls) {
        return SkuImageResponse.builder()
                .id(image.getId())
                .imageUrl(urls.publicUrl(image.getImageUrl()))
                .altText(image.getAltText())
                .displayOrder(image.getDisplayOrder())
                .isPrimary(image.isPrimaryImage())
                .build();
    }
}
