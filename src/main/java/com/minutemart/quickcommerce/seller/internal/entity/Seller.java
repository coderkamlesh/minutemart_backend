package com.minutemart.quickcommerce.seller.internal.entity;

import com.minutemart.quickcommerce.seller.internal.dto.SellerBusinessDetails;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerType;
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
@Table(name = "seller", schema = "seller")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Seller {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "owner_account_id", nullable = false, updatable = false)
    private UUID ownerAccountId;

    @Column(name = "seller_code", nullable = false, updatable = false, length = 36)
    private String sellerCode;

    @Column(name = "legal_name", nullable = false, length = 200)
    private String legalName;

    @Column(name = "display_name", nullable = false, length = 120)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(name = "seller_type", nullable = false, length = 32)
    private SellerType sellerType;

    @Column(name = "gst_number", length = 15)
    private String gstNumber;

    @Column(name = "pan_number", length = 10)
    private String panNumber;

    @Column(name = "contact_email", length = 254)
    private String contactEmail;

    @Column(name = "contact_phone", length = 16)
    private String contactPhone;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private SellerStatus status;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    // Null means the administrator has not yet assessed applicability.
    @Column(name = "food_supplier") private Boolean foodSupplier;
    @Column(name = "business_registration_required") private Boolean businessRegistrationRequired;
    @Column(name = "rejected_by") private UUID rejectedBy;
    @Column(name = "rejected_at") private Instant rejectedAt;
    @Column(name = "suspended_by") private UUID suspendedBy;
    @Column(name = "suspended_at") private Instant suspendedAt;
    @Column(name = "suspension_reason", length = 500) private String suspensionReason;
    @Column(name = "reactivated_by") private UUID reactivatedBy;
    @Column(name = "reactivated_at") private Instant reactivatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    public Seller(UUID ownerAccountId, SellerBusinessDetails business, Instant now) {
        this.ownerAccountId = Objects.requireNonNull(ownerAccountId);
        sellerCode = "SEL-" + UUID.randomUUID().toString().replace("-", "");
        status = SellerStatus.DRAFT;
        createdAt = Objects.requireNonNull(now);
        apply(business, now);
    }

    public void requireDraft() {
        if (status != SellerStatus.DRAFT) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.SELLER_NOT_EDITABLE);
        }
    }

    public void revise(SellerBusinessDetails business, long expectedVersion, Instant now) {
        requireDraft();
        requireVersion(expectedVersion);
        if (sellerType != business.sellerType() || !Objects.equals(legalName, business.legalName())
                || !Objects.equals(panNumber, business.panNumber()) || !Objects.equals(gstNumber, business.gstNumber())) {
            foodSupplier = null;
            businessRegistrationRequired = null;
        }
        apply(business, now);
    }

    public void requireVersion(long expectedVersion) {
        if (version != expectedVersion) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.SELLER_VERSION_CONFLICT);
        }
    }

    public void requireAdmin(UUID admin) {
        if (ownerAccountId.equals(Objects.requireNonNull(admin))) {
            throw new SellerException(HttpStatus.FORBIDDEN, SellerErrorCode.SELLER_SELF_REVIEW);
        }
    }

    public void requireStatus(SellerStatus expected) {
        if (status != expected) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.SELLER_TRANSITION_INVALID);
        }
    }

    public void classify(UUID admin, boolean food, boolean registration, Instant now) {
        requireAdmin(admin);
        if (status != SellerStatus.DRAFT) { requireStatus(SellerStatus.PENDING_VERIFICATION); }
        foodSupplier = food;
        businessRegistrationRequired = registration;
        updatedAt = now;
    }

    public void submit(Instant now) {
        requireDraft();
        status = SellerStatus.PENDING_VERIFICATION;
        submittedAt = updatedAt = now;
    }

    public void reopen(Instant now) {
        requireStatus(SellerStatus.REJECTED);
        status = SellerStatus.DRAFT;
        submittedAt = rejectedAt = null;
        rejectedBy = null;
        rejectionReason = null;
        updatedAt = now;
    }

    public void approve(UUID admin, Instant now) {
        requireAdmin(admin);
        requireStatus(SellerStatus.PENDING_VERIFICATION);
        requireClassified();
        status = SellerStatus.APPROVED;
        approvedBy = admin;
        approvedAt = updatedAt = now;
    }

    public void reject(UUID admin, String reason, Instant now) {
        requireAdmin(admin);
        requireStatus(SellerStatus.PENDING_VERIFICATION);
        rejectionReason = requireReason(reason);
        status = SellerStatus.REJECTED;
        rejectedBy = admin;
        rejectedAt = updatedAt = now;
    }

    public void suspend(UUID admin, String reason, Instant now) {
        requireAdmin(admin);
        requireStatus(SellerStatus.APPROVED);
        suspensionReason = requireReason(reason);
        status = SellerStatus.SUSPENDED;
        suspendedBy = admin;
        suspendedAt = updatedAt = now;
    }

    public void reactivate(UUID admin, Instant now) {
        requireAdmin(admin);
        requireStatus(SellerStatus.SUSPENDED);
        requireClassified();
        status = SellerStatus.APPROVED;
        reactivatedBy = admin;
        reactivatedAt = updatedAt = now;
        suspendedAt = null;
        suspendedBy = null;
        suspensionReason = null;
    }

    public void requireClassified() {
        if (foodSupplier == null || businessRegistrationRequired == null) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.SELLER_CLASSIFICATION_REQUIRED);
        }
    }

    private static String requireReason(String reason) {
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new SellerException(HttpStatus.BAD_REQUEST, SellerErrorCode.SELLER_REASON_REQUIRED);
        }
        return reason.strip();
    }

    private void apply(SellerBusinessDetails business, Instant now) {
        if (business.gstNumber() != null && business.panNumber() != null
                && !business.gstNumber().startsWith(business.panNumber(), 2)) {
            throw new SellerException(HttpStatus.BAD_REQUEST, SellerErrorCode.SELLER_TAX_ID_MISMATCH);
        }
        legalName = Objects.requireNonNull(business.legalName());
        displayName = Objects.requireNonNull(business.displayName());
        sellerType = Objects.requireNonNull(business.sellerType());
        gstNumber = business.gstNumber();
        panNumber = business.panNumber();
        contactEmail = business.contactEmail();
        contactPhone = business.contactPhone();
        updatedAt = Objects.requireNonNull(now);
    }
}
