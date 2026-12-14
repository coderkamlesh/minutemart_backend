package com.minutemart.quickcommerce.seller.internal.entity;

import com.minutemart.quickcommerce.seller.internal.dto.AgreementTerms;
import com.minutemart.quickcommerce.seller.internal.enums.AgreementStatus;
import com.minutemart.quickcommerce.seller.internal.enums.OwnershipTransferPoint;
import com.minutemart.quickcommerce.seller.internal.enums.PaymentDueBasis;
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
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "seller_agreement", schema = "seller")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SellerAgreement {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "seller_id", nullable = false, updatable = false)
    private UUID sellerId;

    @Column(name = "agreement_number", nullable = false, length = 40, updatable = false)
    private String agreementNumber;

    @Column(name = "payment_cycle_days", nullable = false)
    private int paymentCycleDays;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_due_basis", nullable = false, length = 32)
    private PaymentDueBasis paymentDueBasis;

    @Enumerated(EnumType.STRING)
    @Column(name = "ownership_transfer_point", nullable = false, length = 32)
    private OwnershipTransferPoint ownershipTransferPoint;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_until", nullable = false)
    private LocalDate effectiveUntil;

    @Column(name = "storage_object_id")
    private UUID storageObjectId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private AgreementStatus status;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "accepted_by")
    private UUID acceptedBy;

    @Column(name = "accepted_at")
    private Instant acceptedAt;

    @Column(name = "rejected_by")
    private UUID rejectedBy;

    @Column(name = "rejected_at")
    private Instant rejectedAt;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "terminated_by")
    private UUID terminatedBy;

    @Column(name = "terminated_at")
    private Instant terminatedAt;

    @Column(name = "termination_reason", length = 500)
    private String terminationReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version @Column(nullable = false)
    private long version;

    public SellerAgreement(UUID sellerId, UUID admin, AgreementTerms terms, Instant now) {
        this.sellerId = Objects.requireNonNull(sellerId);
        this.createdBy = Objects.requireNonNull(admin);
        agreementNumber = "AGR-" + UUID.randomUUID();
        createdAt = now;
        status = AgreementStatus.DRAFT;
        revise(terms, now);
    }

    public static LocalDate businessDate(Instant now) {
        return LocalDate.ofInstant(now, BUSINESS_ZONE);
    }

    public boolean expired(LocalDate date) {
        return date.isAfter(effectiveUntil);
    }

    public boolean active(LocalDate date) {
        return status == AgreementStatus.ACCEPTED && !date.isBefore(effectiveFrom) && !expired(date);
    }

    public void requireVersion(long expected) {
        if (version != expected) { throw conflict(); }
    }

    public void requireDraft() {
        if (status != AgreementStatus.DRAFT) { throw conflict(); }
    }

    public void revise(AgreementTerms terms, Instant now) {
        requireDraft();
        if (terms.effectiveFrom().isAfter(terms.effectiveUntil())
                || terms.effectiveUntil().isBefore(businessDate(now))
                || terms.paymentCycleDays() < 0 || terms.paymentCycleDays() > 365) {
            throw invalid();
        }
        paymentCycleDays = terms.paymentCycleDays();
        paymentDueBasis = terms.paymentDueBasis();
        ownershipTransferPoint = terms.ownershipTransferPoint();
        effectiveFrom = terms.effectiveFrom();
        effectiveUntil = terms.effectiveUntil();
        storageObjectId = null;
        updatedAt = now;
    }

    public void attach(UUID storageId, Instant now) {
        requireDraft();
        storageObjectId = Objects.requireNonNull(storageId);
        updatedAt = now;
    }

    public void send(Instant now) {
        requireDraft();
        if (storageObjectId == null) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.AGREEMENT_PDF_REQUIRED);
        }
        if (expired(businessDate(now))) { throw conflict(); }
        status = AgreementStatus.PENDING_ACCEPTANCE;
        sentAt = updatedAt = now;
    }

    public void accept(UUID owner, Instant now) {
        if (status != AgreementStatus.PENDING_ACCEPTANCE || expired(businessDate(now))) { throw conflict(); }
        acceptedBy = Objects.requireNonNull(owner);
        status = AgreementStatus.ACCEPTED;
        acceptedAt = updatedAt = now;
    }

    public void reject(UUID owner, String reason, Instant now) {
        if (status != AgreementStatus.PENDING_ACCEPTANCE) { throw conflict(); }
        rejectionReason = requireReason(reason);
        rejectedBy = Objects.requireNonNull(owner);
        status = AgreementStatus.REJECTED;
        rejectedAt = updatedAt = now;
    }

    public void terminate(UUID admin, String reason, Instant now) {
        if (status != AgreementStatus.ACCEPTED || expired(businessDate(now))) { throw conflict(); }
        terminationReason = requireReason(reason);
        terminatedBy = Objects.requireNonNull(admin);
        status = AgreementStatus.TERMINATED;
        terminatedAt = updatedAt = now;
    }

    private static String requireReason(String reason) {
        if (reason == null || reason.isBlank() || reason.length() > 500) { throw invalid(); }
        return reason.strip();
    }

    private static SellerException invalid() {
        return new SellerException(HttpStatus.BAD_REQUEST, SellerErrorCode.AGREEMENT_INVALID);
    }

    private static SellerException conflict() {
        return new SellerException(HttpStatus.CONFLICT, SellerErrorCode.AGREEMENT_CONFLICT);
    }
}
