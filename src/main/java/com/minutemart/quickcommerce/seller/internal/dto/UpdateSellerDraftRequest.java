package com.minutemart.quickcommerce.seller.internal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record UpdateSellerDraftRequest(
        @NotNull @PositiveOrZero Long version,
        @NotNull @Valid SellerBusinessDetails business) {
}
