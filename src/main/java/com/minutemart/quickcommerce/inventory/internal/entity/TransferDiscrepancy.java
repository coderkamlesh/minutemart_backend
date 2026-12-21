package com.minutemart.quickcommerce.inventory.internal.entity;

import com.minutemart.quickcommerce.inventory.internal.enums.DiscrepancyType;
import com.minutemart.quickcommerce.inventory.internal.enums.Resolution;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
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
@Table(name = "transfer_discrepancy", schema = "inventory")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TransferDiscrepancy {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "receipt_item_id", nullable = false)
    private UUID receiptItemId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 24)
    private DiscrepancyType type;

    @Column(name = "quantity", nullable = false)
    private long quantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution", length = 24)
    private Resolution resolution;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "resolved_by")
    private UUID resolvedBy;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    public TransferDiscrepancy(UUID receiptItemId, DiscrepancyType type, long quantity) {
        this.receiptItemId = receiptItemId;
        this.type = type;
        this.quantity = quantity;
    }

    public void resolve(Resolution action, String reason, UUID actor) {
        if (resolution != null || (type == DiscrepancyType.DAMAGED) != (action == Resolution.DISPOSED)) {
            throw new TransferException(TransferError.TRANSFER_INVALID_STATE);
        }
        resolution = action;
        this.reason = reason.strip();
        resolvedBy = actor;
        resolvedAt = Instant.now();
    }
}
