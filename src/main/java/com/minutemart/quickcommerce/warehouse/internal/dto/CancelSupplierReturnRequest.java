package com.minutemart.quickcommerce.warehouse.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelSupplierReturnRequest(@NotBlank @Size(max = 500) String reason) {
}
