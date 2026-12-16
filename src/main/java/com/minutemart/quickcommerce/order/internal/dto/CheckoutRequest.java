package com.minutemart.quickcommerce.order.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CheckoutRequest(
        @NotBlank @Size(max = 100) String checkoutKey,
        @NotNull UUID cartId,
        @NotNull @PositiveOrZero Long expectedRevision,
        @NotNull @Pattern(regexp = "[0-9a-f]{64}") String fingerprint) {
}
