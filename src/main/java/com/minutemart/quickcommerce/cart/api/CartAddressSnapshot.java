package com.minutemart.quickcommerce.cart.api;

import java.math.BigDecimal;
import java.util.UUID;
import lombok.Builder;

@Builder
public record CartAddressSnapshot(
        UUID id,
        String recipientName,
        String recipientPhone,
        String addressLine1,
        String addressLine2,
        String landmark,
        String city,
        String state,
        String postalCode,
        String countryCode,
        BigDecimal latitude,
        BigDecimal longitude,
        String deliveryInstructions) {
}
