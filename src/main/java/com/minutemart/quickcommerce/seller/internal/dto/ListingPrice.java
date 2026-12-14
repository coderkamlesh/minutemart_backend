package com.minutemart.quickcommerce.seller.internal.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record ListingPrice(@NotNull @Positive @Digits(integer = 14, fraction = 2) BigDecimal supplyPrice) {}
