package com.minutemart.quickcommerce.customer.internal.dto;

import com.minutemart.quickcommerce.customer.api.AddressLabel;
import com.minutemart.quickcommerce.customer.internal.entity.CustomerAddress;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record CustomerAddressResponse(
        UUID id,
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
        boolean isDefault,
        Instant createdAt,
        Instant updatedAt) {

    public static CustomerAddressResponse from(CustomerAddress address) {
        return CustomerAddressResponse.builder()
                .id(address.getId())
                .label(address.getLabel())
                .customLabel(address.getCustomLabel())
                .recipientName(address.getRecipientName())
                .recipientPhone(address.getRecipientPhone())
                .addressLine1(address.getAddressLine1())
                .addressLine2(address.getAddressLine2())
                .landmark(address.getLandmark())
                .city(address.getCity())
                .state(address.getState())
                .postalCode(address.getPostalCode())
                .countryCode(address.getCountryCode())
                .latitude(address.getLatitude())
                .longitude(address.getLongitude())
                .deliveryInstructions(address.getDeliveryInstructions())
                .isDefault(address.isDefaultAddress())
                .createdAt(address.getCreatedAt())
                .updatedAt(address.getUpdatedAt())
                .build();
    }
}
