package com.minutemart.quickcommerce.seller.internal.entity;

import com.minutemart.quickcommerce.seller.internal.dto.SellerDocumentUpload;
import com.minutemart.quickcommerce.seller.internal.enums.DocumentState;
import com.minutemart.quickcommerce.seller.internal.enums.DocumentVerificationStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerDocumentType;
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
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "seller_document", schema = "seller")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SellerDocument {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "seller_id", nullable = false, updatable = false)
    private UUID sellerId;

    @Enumerated(EnumType.STRING) @Column(name = "document_type", nullable = false, length = 32)
    private SellerDocumentType documentType;

    @Column(name = "document_number", length = 80)
    private String documentNumber;

    @Column(name = "storage_object_id", nullable = false, updatable = false)
    private UUID storageObjectId;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(nullable = false, length = 64)
    private String fingerprint;

    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32)
    private DocumentState state;

    @Enumerated(EnumType.STRING) @Column(name = "verification_status", nullable = false, length = 16)
    private DocumentVerificationStatus verificationStatus;

    @Column(name = "reviewed_by") private UUID reviewedBy;
    @Column(name = "reviewed_at") private Instant reviewedAt;
    @Column(name = "rejection_reason", length = 500) private String rejectionReason;
    @Column(name = "expires_at") private Instant expiresAt;
    @Column(name = "retry_at") private Instant retryAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    public SellerDocument(UUID sellerId, SellerDocumentType type, SellerDocumentUpload upload,
            UUID storageId, String fingerprint, Instant now) {
        this.sellerId = sellerId;
        this.documentType = type;
        this.documentNumber = upload.documentNumber();
        this.expiresAt = upload.expiresAt();
        this.storageObjectId = storageId;
        this.idempotencyKey = upload.idempotencyKey();
        this.fingerprint = fingerprint;
        this.state = DocumentState.STAGED;
        this.verificationStatus = DocumentVerificationStatus.PENDING;
        this.createdAt = now;
        this.updatedAt = now;
        this.retryAt = now;
    }

    public boolean expired(Instant now) {
        return expiresAt != null && !expiresAt.isAfter(now);
    }

    public boolean verifiedAt(Instant now) {
        return state == DocumentState.ACTIVE && verificationStatus == DocumentVerificationStatus.VERIFIED
                && !expired(now);
    }

    public void checkReplay(UUID storageId, String fingerprint) {
        if ((state != DocumentState.ACTIVE && state != DocumentState.STAGED)
                || !storageObjectId.equals(storageId) || !this.fingerprint.equals(fingerprint)) {
            throw conflict();
        }
    }

    public void activate(Instant now) {
        if (state != DocumentState.STAGED || expired(now)) { throw conflict(); }
        state = DocumentState.ACTIVE;
        retryAt = null;
        updatedAt = now;
    }

    public void verify(UUID reviewer, Instant now) {
        if (expired(now)) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.SELLER_DOCUMENT_EXPIRED);
        }
        review(reviewer, DocumentVerificationStatus.VERIFIED, now);
    }

    public void reject(UUID reviewer, String reason, Instant now) {
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new SellerException(HttpStatus.BAD_REQUEST, SellerErrorCode.SELLER_DOCUMENT_METADATA_INVALID);
        }
        review(reviewer, DocumentVerificationStatus.REJECTED, now);
        rejectionReason = reason.strip();
    }

    private void review(UUID reviewer, DocumentVerificationStatus decision, Instant now) {
        if (state != DocumentState.ACTIVE || verificationStatus != DocumentVerificationStatus.PENDING) {
            throw conflict();
        }
        verificationStatus = decision;
        reviewedBy = reviewer;
        reviewedAt = now;
        updatedAt = now;
    }

    public void retire(Instant now) {
        if (state != DocumentState.ACTIVE && state != DocumentState.STAGED) { throw conflict(); }
        state = DocumentState.DELETE_PENDING;
        updatedAt = now;
        retryAt = now;
    }

    public void deleted(Instant now) {
        if (state != DocumentState.DELETE_PENDING) { throw conflict(); }
        state = DocumentState.DELETED;
        documentNumber = null;
        retryAt = null;
        updatedAt = now;
    }

    public void retryLater(Instant next) {
        if (state == DocumentState.STAGED || state == DocumentState.DELETE_PENDING) {
            retryAt = next;
        }
    }

    private static SellerException conflict() {
        return new SellerException(HttpStatus.CONFLICT, SellerErrorCode.SELLER_DOCUMENT_CONFLICT);
    }
}
