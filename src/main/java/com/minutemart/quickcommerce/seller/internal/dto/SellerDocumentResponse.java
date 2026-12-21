package com.minutemart.quickcommerce.seller.internal.dto;

import com.minutemart.quickcommerce.seller.internal.entity.SellerDocument;
import com.minutemart.quickcommerce.seller.internal.enums.DocumentVerificationStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerDocumentType;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record SellerDocumentResponse(
        UUID id,
        SellerDocumentType documentType,
        String documentNumber,
        DocumentVerificationStatus verificationStatus,
        Instant reviewedAt,
        String rejectionReason,
        Instant expiresAt,
        boolean expired,
        Instant createdAt) {

    public static SellerDocumentResponse from(SellerDocument document) {
        return SellerDocumentResponse.builder()
                .id(document.getId())
                .documentType(document.getDocumentType())
                .documentNumber(mask(document.getDocumentNumber()))
                .verificationStatus(document.getVerificationStatus())
                .reviewedAt(document.getReviewedAt())
                .rejectionReason(document.getRejectionReason())
                .expiresAt(document.getExpiresAt())
                .expired(document.expired(Instant.now()))
                .createdAt(document.getCreatedAt())
                .build();
    }

    private static String mask(String number) {
        if (number == null) { return null; }
        return number.length() <= 4 ? "****" : "****" + number.substring(number.length() - 4);
    }
}
