package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrder;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Builder;

@Builder
public record OrderAgreement(
        UUID agreementId, String agreementNumber, long agreementVersion, int paymentCycleDays,
        String paymentDueBasis, String ownershipTransferPoint, LocalDate effectiveFrom,
        LocalDate effectiveUntil) {

    public static OrderAgreement from(PurchaseOrder row) {
        return OrderAgreement.builder()
                .agreementId(row.getAgreementId())
                .agreementNumber(row.getAgreementNumber())
                .agreementVersion(row.getAgreementVersion())
                .paymentCycleDays(row.getPaymentCycleDays())
                .paymentDueBasis(row.getPaymentDueBasis())
                .ownershipTransferPoint(row.getOwnershipTransferPoint())
                .effectiveFrom(row.getEffectiveFrom())
                .effectiveUntil(row.getEffectiveUntil())
                .build();
    }
}
