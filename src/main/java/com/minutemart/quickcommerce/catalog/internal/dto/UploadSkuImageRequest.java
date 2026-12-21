package com.minutemart.quickcommerce.catalog.internal.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UploadSkuImageRequest(
        @NotBlank @Size(max = 128) String idempotencyKey,
        @Size(max = 255) String altText,
        @Min(0) Integer displayOrder,
        Boolean isPrimary) {}
