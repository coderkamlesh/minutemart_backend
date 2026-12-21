package com.minutemart.quickcommerce.store.internal.entity;

import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "replenishment_request_status_history", schema = "store")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReplenishmentRequestStatusHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "request_id", nullable = false, updatable = false)
    private UUID requestId;

    @Column(name = "request_version", nullable = false, updatable = false)
    private long requestVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", updatable = false, length = 24)
    private ReplenishmentStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, updatable = false, length = 24)
    private ReplenishmentStatus newStatus;

    @Column(updatable = false, length = 500)
    private String reason;

    @Column(name = "changed_by", nullable = false, updatable = false)
    private UUID changedBy;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;

    public ReplenishmentRequestStatusHistory(ReplenishmentRequest request, ReplenishmentStatus previous, String reason) {
        requestId = request.getId();
        requestVersion = request.getVersion();
        previousStatus = previous;
        newStatus = request.getStatus();
        this.reason = reason;
        changedBy = request.getUpdatedBy();
        changedAt = request.getUpdatedAt();
    }
}
