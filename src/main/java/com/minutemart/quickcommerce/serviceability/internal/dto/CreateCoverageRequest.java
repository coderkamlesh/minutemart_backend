package com.minutemart.quickcommerce.serviceability.internal.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;

public record CreateCoverageRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z]{2}$") String countryCode,
        @NotBlank @Pattern(regexp = "^[1-9]\\d{5}$") String postalCode,
        @NotNull UUID storeId,
        @NotNull @Min(1) @Max(1000) Integer priority) {
}
