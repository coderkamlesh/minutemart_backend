package com.minutemart.quickcommerce.seller.internal.dto;

import com.minutemart.quickcommerce.seller.internal.entity.SellerBankAccount;
import com.minutemart.quickcommerce.seller.internal.enums.BankAccountType;
import com.minutemart.quickcommerce.seller.internal.enums.BankVerificationStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record SellerBankAccountResponse(
        UUID id,
        String beneficiaryName,
        String accountNumber,
        BankAccountType accountType,
        String ifscCode,
        BankVerificationStatus verificationStatus,
        UUID verifiedDocumentId,
        Instant reviewedAt,
        String rejectionReason,
        long version) {

    public static SellerBankAccountResponse from(SellerBankAccount account) {
        return SellerBankAccountResponse.builder()
                .id(account.getId())
                .beneficiaryName(account.getBeneficiaryName())
                .accountNumber("XXXXXXXX" + account.getAccountNumberLastFour())
                .accountType(account.getAccountType())
                .ifscCode(account.getIfscCode())
                .verificationStatus(account.getVerificationStatus())
                .verifiedDocumentId(account.getVerifiedDocumentId())
                .reviewedAt(account.getReviewedAt())
                .rejectionReason(account.getRejectionReason())
                .version(account.getVersion())
                .build();
    }
}
