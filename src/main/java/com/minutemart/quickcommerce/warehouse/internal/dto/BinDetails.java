package com.minutemart.quickcommerce.warehouse.internal.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record BinDetails(@NotNull @Positive @Digits(integer = 12, fraction = 3) BigDecimal capacityM3) {
}
