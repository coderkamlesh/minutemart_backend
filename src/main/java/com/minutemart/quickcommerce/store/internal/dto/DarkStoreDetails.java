package com.minutemart.quickcommerce.store.internal.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.Builder;

@Builder
public record DarkStoreDetails(
        @NotNull UUID replenishmentWarehouseId,
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Size(max = 255) String address,
        @NotBlank @Size(max = 100) String city,
        @NotBlank @Size(max = 100) String state,
        @NotBlank @Pattern(regexp = "[1-9][0-9]{5}") String postalCode,
        @NotNull @Digits(integer = 2, fraction = 6) @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
        @NotNull @Digits(integer = 3, fraction = 6) @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
        @NotNull @Positive @Digits(integer = 12, fraction = 3) BigDecimal storageCapacityM3) {
}
