package com.minutemart.quickcommerce.seller.internal.entity;

import com.minutemart.quickcommerce.seller.internal.dto.BankAccountDetails;
import com.minutemart.quickcommerce.seller.internal.enums.BankAccountType;
import com.minutemart.quickcommerce.seller.internal.enums.BankVerificationStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "seller_bank_account", schema = "seller")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SellerBankAccount {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "seller_id", nullable = false, updatable = false)
    private UUID sellerId;

    @Column(name = "beneficiary_name", nullable = false, length = 200)
    private String beneficiaryName;

    @Column(name = "account_number_encrypted", nullable = false, length = 64)
    private String accountNumberEncrypted;

    @Column(name = "account_number_last_four", nullable = false, length = 4)
    private String accountNumberLastFour;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 16)
    private BankAccountType accountType;

    @Column(name = "ifsc_code", nullable = false, length = 11)
    private String ifscCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 16)
    private BankVerificationStatus verificationStatus;

    @Column(name = "verified_document_id") private UUID verifiedDocumentId;
    @Column(name = "reviewed_by") private UUID reviewedBy;
    @Column(name = "reviewed_at") private Instant reviewedAt;
    @Column(name = "rejection_reason", length = 500) private String rejectionReason;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    public SellerBankAccount(UUID sellerId, BankAccountDetails details, String encrypted, Instant now) {
        this.sellerId = Objects.requireNonNull(sellerId);
        createdAt = Objects.requireNonNull(now);
        replace(details, encrypted, now);
    }

    public void requireCurrent(UUID expectedId, long expectedVersion) {
        if (!Objects.equals(id, expectedId) || version != expectedVersion) {
            throw conflict();
        }
    }

    public void replace(BankAccountDetails details, String encrypted, Instant now) {
        beneficiaryName = details.beneficiaryName();
        accountType = details.accountType();
        ifscCode = details.ifscCode();
        accountNumberEncrypted = Objects.requireNonNull(encrypted);
        String number = details.accountNumber();
        accountNumberLastFour = number.substring(number.length() - 4);
        resetReview(now);
    }

    public void verify(UUID reviewer, UUID documentId, Instant now) {
        Objects.requireNonNull(documentId);
        review(reviewer, BankVerificationStatus.VERIFIED, now);
        verifiedDocumentId = documentId;
    }

    public void reject(UUID reviewer, String reason, Instant now) {
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new IllegalArgumentException("A rejection reason is required.");
        }
        review(reviewer, BankVerificationStatus.REJECTED, now);
        rejectionReason = reason.strip();
    }

    public void invalidateCheque(UUID retiredDocumentId, Instant now) {
        if (verifiedDocumentId != null && verifiedDocumentId.equals(retiredDocumentId)) {
            resetReview(now);
        }
    }

    private void resetReview(Instant now) {
        verificationStatus = BankVerificationStatus.PENDING;
        verifiedDocumentId = null;
        reviewedBy = null;
        reviewedAt = null;
        rejectionReason = null;
        updatedAt = now;
    }

    private void review(UUID reviewer, BankVerificationStatus decision, Instant now) {
        if (verificationStatus != BankVerificationStatus.PENDING) { throw conflict(); }
        reviewedBy = Objects.requireNonNull(reviewer);
        verificationStatus = decision;
        reviewedAt = now;
        updatedAt = now;
    }

    private static SellerException conflict() {
        return new SellerException(HttpStatus.CONFLICT, SellerErrorCode.SELLER_BANK_ACCOUNT_CONFLICT);
    }
}
