package com.minutemart.quickcommerce.cart.internal.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record SetCartItemRequest(@NotNull @Min(1) @Max(99) Integer quantity) {
}
