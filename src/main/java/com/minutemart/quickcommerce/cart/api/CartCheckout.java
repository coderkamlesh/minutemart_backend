package com.minutemart.quickcommerce.cart.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

@Builder
public record CartCheckout(
        UUID cartId,
        long revision,
        String fingerprint,
        UUID addressId,
        UUID storeId,
        CartAddressSnapshot address,
        String currency,
        List<CartCheckoutLine> lines,
        BigDecimal subtotal,
        BigDecimal discountTotal,
        BigDecimal deliveryFee,
        BigDecimal handlingFee,
        BigDecimal total,
        Instant quoteTime,
        Long coverageRevision,
        boolean valid,
        List<CartInvalidReason> invalidReasons) {

    public CartCheckout {
        lines = lines == null ? List.of() : List.copyOf(lines);
        invalidReasons = invalidReasons == null ? List.of() : List.copyOf(invalidReasons);
    }
}
