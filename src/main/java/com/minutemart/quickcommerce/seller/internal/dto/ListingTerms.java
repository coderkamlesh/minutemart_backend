package com.minutemart.quickcommerce.seller.internal.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record ListingTerms(
        @NotBlank @Size(max = 80) String sellerSkuCode,
        @NotNull @Positive @Digits(integer = 14, fraction = 2) BigDecimal proposedSupplyPrice,
        @NotNull @Positive Integer minimumOrderQuantity,
        @NotNull @PositiveOrZero Integer leadTimeDays) {

    public ListingTerms {
        sellerSkuCode = sellerSkuCode == null ? null : sellerSkuCode.strip();
    }
}
