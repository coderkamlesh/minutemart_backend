package com.minutemart.quickcommerce.catalog.internal.dto;

import com.minutemart.quickcommerce.catalog.internal.entity.Brand;
import com.minutemart.quickcommerce.catalog.internal.enums.CatalogStatus;
import com.minutemart.quickcommerce.shared.media.MediaUrlResolver;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record BrandResponse(
        UUID id,
        String name,
        String slug,
        String logoUrl,
        CatalogStatus status,
        Instant updatedAt) {

    public static BrandResponse from(Brand brand, MediaUrlResolver urls) {
        return BrandResponse.builder()
                .id(brand.getId())
                .name(brand.getName())
                .slug(brand.getSlug())
                .logoUrl(urls.publicUrl(brand.getLogoUrl()))
                .status(brand.getStatus())
                .updatedAt(brand.getUpdatedAt())
                .build();
    }
}
