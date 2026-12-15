package com.minutemart.quickcommerce.serviceability.internal.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record UpdateCoverageRequest(@NotNull @Min(1) @Max(1000) Integer priority) {
}
