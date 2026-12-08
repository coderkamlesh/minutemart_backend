package com.minutemart.quickcommerce.customer.api;

import java.math.BigDecimal;
import java.util.UUID;
import lombok.Builder;

@Builder
public record CustomerAddressSnapshot(
        UUID id,
        UUID customerId,
        AddressLabel label,
        String customLabel,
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
        String deliveryInstructions,
        boolean isDefault) {
}
