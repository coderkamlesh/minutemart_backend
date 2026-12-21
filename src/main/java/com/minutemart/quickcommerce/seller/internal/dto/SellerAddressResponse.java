package com.minutemart.quickcommerce.seller.internal.dto;

import com.minutemart.quickcommerce.seller.internal.entity.SellerAddress;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record SellerAddressResponse(
        UUID id,
        SellerAddressDetails address,
        boolean isDefault,
        long version,
        Instant createdAt,
        Instant updatedAt) {

    public static SellerAddressResponse from(SellerAddress source) {
        return SellerAddressResponse.builder()
                .id(source.getId())
                .address(SellerAddressDetails.builder()
                        .addressType(source.getAddressType())
                        .addressLine1(source.getAddressLine1())
                        .addressLine2(source.getAddressLine2())
                        .city(source.getCity())
                        .state(source.getState())
                        .postalCode(source.getPostalCode())
                        .countryCode(source.getCountryCode())
                        .build())
                .isDefault(source.isDefaultAddress())
                .version(source.getVersion())
                .createdAt(source.getCreatedAt())
                .updatedAt(source.getUpdatedAt())
                .build();
    }
}
