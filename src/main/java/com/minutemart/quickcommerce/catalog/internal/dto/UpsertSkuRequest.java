package com.minutemart.quickcommerce.catalog.internal.dto;

import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.catalog.api.UnitOfMeasure;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import lombok.Builder;

@Builder
public record UpsertSkuRequest(
        @NotBlank(message = "SKU code is required.")
        @Size(max = 64, message = "SKU code must not exceed 64 characters.")
        @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "SKU code may contain only letters, digits, hyphens, and underscores.")
        String skuCode,

        @NotBlank(message = "SKU name is required.")
        @Size(max = 200, message = "SKU name must not exceed 200 characters.")
        String name,

        @NotNull(message = "Pack quantity is required.")
        @DecimalMin(value = "0.001", message = "Pack quantity must be greater than zero.")
        BigDecimal packQuantity,

        @NotNull(message = "Unit of measure is required.")
        UnitOfMeasure unitOfMeasure,

        @DecimalMin(value = "0.001", message = "Net weight must be greater than zero.")
        BigDecimal netWeight,

        @DecimalMin(value = "0.001", message = "Gross weight must be greater than zero.")
        BigDecimal grossWeight,

        @Digits(integer = 5, fraction = 3) BigDecimal packLengthCm,
        @Digits(integer = 5, fraction = 3) BigDecimal packWidthCm,
        @Digits(integer = 5, fraction = 3) BigDecimal packHeightCm,

        @Min(value = 1, message = "Shelf life days must be at least 1.")
        Integer shelfLifeDays,

        StorageType storageType,

        Boolean perishable,

        SkuStatus status) {
}
