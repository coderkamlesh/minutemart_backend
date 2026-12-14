package com.minutemart.quickcommerce.seller.internal.dto;

import com.minutemart.quickcommerce.seller.internal.entity.SellerAgreement;
import com.minutemart.quickcommerce.seller.internal.enums.AgreementStatus;
import com.minutemart.quickcommerce.seller.internal.enums.OwnershipTransferPoint;
import com.minutemart.quickcommerce.seller.internal.enums.PaymentDueBasis;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Builder;

@Builder
public record AgreementResponse(
        UUID id,
        UUID sellerId,
        String agreementNumber,
        int paymentCycleDays,
        PaymentDueBasis paymentDueBasis,
        OwnershipTransferPoint ownershipTransferPoint,
        LocalDate effectiveFrom,
        LocalDate effectiveUntil,
        AgreementStatus status,
        UUID createdBy,
        Instant sentAt,
        UUID acceptedBy,
        Instant acceptedAt,
        UUID rejectedBy,
        Instant rejectedAt,
        String rejectionReason,
        UUID terminatedBy,
        Instant terminatedAt,
        String terminationReason,
        Instant createdAt,
        Instant updatedAt,
        long version,
        boolean hasDocument,
        boolean active,
        boolean expired) {

    public static AgreementResponse from(SellerAgreement agreement) {
        LocalDate today = SellerAgreement.businessDate(Instant.now());
        return AgreementResponse.builder()
                .id(agreement.getId())
                .sellerId(agreement.getSellerId())
                .agreementNumber(agreement.getAgreementNumber())
                .paymentCycleDays(agreement.getPaymentCycleDays())
                .paymentDueBasis(agreement.getPaymentDueBasis())
                .ownershipTransferPoint(agreement.getOwnershipTransferPoint())
                .effectiveFrom(agreement.getEffectiveFrom())
                .effectiveUntil(agreement.getEffectiveUntil())
                .status(agreement.getStatus())
                .createdBy(agreement.getCreatedBy())
                .sentAt(agreement.getSentAt())
                .acceptedBy(agreement.getAcceptedBy())
                .acceptedAt(agreement.getAcceptedAt())
                .rejectedBy(agreement.getRejectedBy())
                .rejectedAt(agreement.getRejectedAt())
                .rejectionReason(agreement.getRejectionReason())
                .terminatedBy(agreement.getTerminatedBy())
                .terminatedAt(agreement.getTerminatedAt())
                .terminationReason(agreement.getTerminationReason())
                .createdAt(agreement.getCreatedAt())
                .updatedAt(agreement.getUpdatedAt())
                .version(agreement.getVersion())
                .hasDocument(agreement.getStorageObjectId() != null)
                .active(agreement.active(today))
                .expired(agreement.expired(today))
                .build();
    }
}
