package com.minutemart.quickcommerce.store.internal.entity;

import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentPriority;
import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentStatus;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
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
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "replenishment_request", schema = "store")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReplenishmentRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "request_number", nullable = false, updatable = false, length = 40)
    private String requestNumber;

    @Column(name = "idempotency_key", nullable = false, updatable = false, length = 100)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, updatable = false, length = 64)
    private String requestHash;

    @Column(name = "store_id", nullable = false, updatable = false)
    private UUID storeId;

    @Column(name = "warehouse_id", nullable = false, updatable = false)
    private UUID warehouseId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ReplenishmentStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ReplenishmentPriority priority;

    @Column(name = "requested_by", nullable = false, updatable = false)
    private UUID requestedBy;

    @Column(name = "requested_at", nullable = false, updatable = false)
    private Instant requestedAt;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "reviewed_by")
    private UUID reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "review_reason", length = 500)
    private String reviewReason;

    @Column(name = "updated_by", nullable = false)
    private UUID updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    public ReplenishmentRequest(UUID storeId, UUID warehouseId, String key, String hash,
            ReplenishmentPriority priority, UUID actor) {
        this.storeId = storeId;
        this.warehouseId = warehouseId;
        requestNumber = "RR-" + UUID.randomUUID();
        idempotencyKey = key;
        requestHash = hash;
        status = ReplenishmentStatus.DRAFT;
        this.priority = priority;
        requestedBy = actor;
        touch(actor);
        requestedAt = updatedAt;
    }

    public void requireMatchingRequest(String hash) {
        if (!requestHash.equals(hash)) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.REPLENISHMENT_KEY_CONFLICT);
        }
    }

    public void revise(ReplenishmentPriority priority, UUID actor) {
        requireDraft();
        this.priority = priority;
        touch(actor);
    }

    public void submit(UUID actor) {
        requireDraft();
        status = ReplenishmentStatus.SUBMITTED;
        touch(actor);
        submittedAt = updatedAt;
    }

    public void cancel(UUID actor) {
        if (status != ReplenishmentStatus.DRAFT && status != ReplenishmentStatus.SUBMITTED) {
            throw invalidTransition();
        }
        status = ReplenishmentStatus.CANCELLED;
        touch(actor);
    }

    public void requireSubmitted() {
        if (status != ReplenishmentStatus.SUBMITTED) {
            throw invalidTransition();
        }
    }

    public void completeReview(List<ReplenishmentRequestItem> items, UUID actor, String reason) {
        requireSubmitted();
        status = reviewStatus(id, items);
        touch(actor);
        reviewedBy = actor;
        // Match persisted timestamp precision so live and replayed approvals are identical.
        reviewedAt = updatedAt.truncatedTo(ChronoUnit.MICROS);
        reviewReason = reason == null || reason.isBlank() ? null : reason.strip();
    }

    static ReplenishmentStatus reviewStatus(UUID requestId, List<ReplenishmentRequestItem> items) {
        if (items.isEmpty()) {
            throw invalidTransition();
        }
        boolean anyApproved = false;
        boolean anyShortfall = false;
        for (var item : items) {
            var approved = item.getApprovedQuantity();
            if (approved == null || !item.getRequestId().equals(requestId)) {
                throw invalidTransition();
            }
            anyApproved |= approved > 0;
            anyShortfall |= approved < item.getRequestedQuantity();
        }
        if (!anyApproved) {
            return ReplenishmentStatus.REJECTED;
        }
        return anyShortfall ? ReplenishmentStatus.PARTIALLY_APPROVED : ReplenishmentStatus.APPROVED;
    }

    public void requireDraft() {
        if (status != ReplenishmentStatus.DRAFT) {
            throw invalidTransition();
        }
    }

    private static DarkStoreException invalidTransition() {
        return new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.REPLENISHMENT_TRANSITION_INVALID);
    }

    private void touch(UUID actor) {
        updatedBy = actor;
        updatedAt = Instant.now();
    }
}
