package com.minutemart.quickcommerce.catalog.internal.dto;

import com.minutemart.quickcommerce.catalog.internal.enums.BarcodeType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddSkuBarcodeRequest(
        @NotBlank(message = "Barcode is required.")
        @Size(max = 64, message = "Barcode must not exceed 64 characters.")
        @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "Barcode may contain only letters, digits, hyphens, and underscores.")
        String barcode,

        @NotNull(message = "Barcode type is required.")
        BarcodeType barcodeType) {
}
