package com.minutemart.quickcommerce.seller.internal.dto;

import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record SellerRegistrationResponse(
        UUID id,
        String sellerCode,
        SellerStatus status,
        SellerBusinessDetails business,
        long version,
        Instant createdAt,
        Instant updatedAt) {

    public static SellerRegistrationResponse from(Seller seller) {
        return SellerRegistrationResponse.builder()
                .id(seller.getId())
                .sellerCode(seller.getSellerCode())
                .status(seller.getStatus())
                .business(SellerBusinessDetails.builder()
                        .legalName(seller.getLegalName())
                        .displayName(seller.getDisplayName())
                        .sellerType(seller.getSellerType())
                        .gstNumber(seller.getGstNumber())
                        .panNumber(seller.getPanNumber())
                        .contactEmail(seller.getContactEmail())
                        .contactPhone(seller.getContactPhone())
                        .build())
                .version(seller.getVersion())
                .createdAt(seller.getCreatedAt())
                .updatedAt(seller.getUpdatedAt())
                .build();
    }
}
