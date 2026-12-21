package com.minutemart.quickcommerce.cart.internal.dto;

import com.minutemart.quickcommerce.cart.api.CartInvalidReason;
import com.minutemart.quickcommerce.cart.internal.enums.CartStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

@Builder
public record CartResponse(
        UUID cartId,
        long revision,
        CartStatus status,
        UUID addressId,
        UUID storeId,
        CartServiceabilityResponse serviceability,
        Instant quoteTime,
        String currency,
        List<CartLineResponse> lines,
        BigDecimal subtotal,
        BigDecimal discountTotal,
        BigDecimal deliveryFee,
        BigDecimal handlingFee,
        BigDecimal total,
        boolean valid,
        List<CartInvalidReason> invalidReasons,
        String fingerprint) {

    public CartResponse {
        lines = lines == null ? List.of() : List.copyOf(lines);
        invalidReasons = invalidReasons == null ? List.of() : List.copyOf(invalidReasons);
    }
}
