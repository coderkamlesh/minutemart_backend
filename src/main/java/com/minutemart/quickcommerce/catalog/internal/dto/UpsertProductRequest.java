package com.minutemart.quickcommerce.catalog.internal.dto;

import com.minutemart.quickcommerce.catalog.internal.enums.ProductStatus;
import com.minutemart.quickcommerce.catalog.internal.enums.ProductType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import lombok.Builder;

@Builder
public record UpsertProductRequest(
        @NotNull(message = "Category ID is required.")
        UUID categoryId,

        UUID brandId,

        @NotBlank(message = "Product name is required.")
        @Size(max = 200, message = "Product name must not exceed 200 characters.")
        String name,

        @NotBlank(message = "Product slug is required.")
        @Size(max = 220, message = "Product slug must not exceed 220 characters.")
        @Pattern(regexp = "^[a-z0-9]+(?:-[a-z0-9]+)*$", message = "Slug must be lowercase kebab-case.")
        String slug,

        @Size(max = 4000, message = "Description must not exceed 4000 characters.")
        String description,

        ProductType productType,

        @Size(max = 150, message = "Manufacturer must not exceed 150 characters.")
        String manufacturer,

        @Pattern(regexp = "^[A-Za-z]{2}$", message = "Country of origin must be a valid ISO 3166-1 alpha-2 code.")
        String countryOfOrigin,

        UUID taxCategoryId,

        ProductStatus status) {
}
