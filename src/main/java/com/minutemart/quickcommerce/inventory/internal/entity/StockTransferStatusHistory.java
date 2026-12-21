package com.minutemart.quickcommerce.inventory.internal.entity;

import com.minutemart.quickcommerce.inventory.internal.enums.TransferAction;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferStatus;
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
@Table(name = "stock_transfer_status_history", schema = "inventory")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StockTransferStatusHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "transfer_id", nullable = false)
    private UUID transferId;

    @Column(name = "transfer_version", nullable = false)
    private long transferVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 24)
    private TransferAction action;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 24)
    private TransferStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 24)
    private TransferStatus newStatus;

    @Column(name = "reference_id", nullable = false)
    private UUID referenceId;

    @Column(name = "changed_by")
    private UUID changedBy;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    public StockTransferStatusHistory(StockTransfer transfer, TransferStatus previous, TransferAction action,
            UUID reference, UUID actor) {
        transferId = transfer.getId();
        transferVersion = transfer.getVersion();
        this.action = action;
        previousStatus = previous;
        newStatus = transfer.getStatus();
        referenceId = reference;
        changedBy = actor;
        changedAt = transfer.getUpdatedAt();
    }
}
