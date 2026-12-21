package com.minutemart.quickcommerce.cart.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

@Builder
public record CartCheckoutLine(
        UUID skuId,
        String skuName,
        String productName,
        BigDecimal packQuantity,
        String unitOfMeasure,
        String imageUrl,
        int quantity,
        long availablePacks,
        boolean valid,
        List<CartInvalidReason> invalidReasons,
        BigDecimal basePrice,
        BigDecimal baseAmount,
        BigDecimal discount,
        BigDecimal netAmount,
        String currency,
        UUID priceId,
        Long priceRevision,
        UUID promotionId,
        Long promotionVersion) {

    public CartCheckoutLine {
        invalidReasons = invalidReasons == null ? List.of() : List.copyOf(invalidReasons);
    }
}
