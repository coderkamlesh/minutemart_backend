package com.minutemart.quickcommerce.catalog.internal.dto;

import com.minutemart.quickcommerce.catalog.internal.enums.CatalogStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import lombok.Builder;

@Builder
public record UpsertCategoryRequest(
        UUID parentId,

        @NotBlank(message = "Category name is required.")
        @Size(max = 120, message = "Category name must not exceed 120 characters.")
        String name,

        @NotBlank(message = "Category slug is required.")
        @Size(max = 140, message = "Category slug must not exceed 140 characters.")
        @Pattern(regexp = "^[a-z0-9]+(?:-[a-z0-9]+)*$", message = "Slug must be lowercase kebab-case.")
        String slug,

        @Size(max = 500, message = "Description must not exceed 500 characters.")
        String description,

        @Size(max = 512, message = "Image URL must not exceed 512 characters.")
        @Pattern(regexp = "^(?:https?://\\S+|/api/v1/catalog/_managed-media/\\S+)$", message = "Image URL must be an HTTP URL or the current managed image URL.")
        String imageUrl,

        @Min(value = 0, message = "Display order must be zero or positive.")
        Integer displayOrder,

        CatalogStatus status) {
}
