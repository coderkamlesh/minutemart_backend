package com.minutemart.quickcommerce.catalog.internal.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddSkuImageRequest(
        @NotBlank(message = "Image URL is required.")
        @Size(max = 512, message = "Image URL must not exceed 512 characters.")
        @Pattern(regexp = "^https?://\\S+$", message = "Image URL must be a valid HTTP or HTTPS URL.")
        String imageUrl,

        @Size(max = 255, message = "Alt text must not exceed 255 characters.")
        String altText,

        @Min(value = 0, message = "Display order must be zero or positive.")
        Integer displayOrder,

        Boolean isPrimary) {
}
