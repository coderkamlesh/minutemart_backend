package com.minutemart.quickcommerce.catalog.internal.dto;

import com.minutemart.quickcommerce.catalog.internal.enums.CatalogStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpsertBrandRequest(
        @NotBlank(message = "Brand name is required.")
        @Size(max = 120, message = "Brand name must not exceed 120 characters.")
        String name,

        @NotBlank(message = "Brand slug is required.")
        @Size(max = 140, message = "Brand slug must not exceed 140 characters.")
        @Pattern(regexp = "^[a-z0-9]+(?:-[a-z0-9]+)*$", message = "Slug must be lowercase kebab-case.")
        String slug,

        @Size(max = 512, message = "Logo URL must not exceed 512 characters.")
        @Pattern(regexp = "^https?://\\S+$", message = "Logo URL must be a valid HTTP or HTTPS URL.")
        String logoUrl,

        CatalogStatus status) {
}
