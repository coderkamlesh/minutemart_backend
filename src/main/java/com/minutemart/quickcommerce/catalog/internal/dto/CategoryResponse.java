package com.minutemart.quickcommerce.catalog.internal.dto;

import com.minutemart.quickcommerce.catalog.internal.entity.Category;
import com.minutemart.quickcommerce.catalog.internal.enums.CatalogStatus;
import com.minutemart.quickcommerce.shared.media.MediaUrlResolver;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record CategoryResponse(
        UUID id,
        UUID parentId,
        String name,
        String slug,
        String description,
        String imageUrl,
        int displayOrder,
        CatalogStatus status,
        Instant updatedAt) {

    public static CategoryResponse from(Category category, MediaUrlResolver urls) {
        return CategoryResponse.builder()
                .id(category.getId())
                .parentId(category.getParentId())
                .name(category.getName())
                .slug(category.getSlug())
                .description(category.getDescription())
                .imageUrl(urls.publicUrl(category.getImageUrl()))
                .displayOrder(category.getDisplayOrder())
                .status(category.getStatus())
                .updatedAt(category.getUpdatedAt())
                .build();
    }
}
