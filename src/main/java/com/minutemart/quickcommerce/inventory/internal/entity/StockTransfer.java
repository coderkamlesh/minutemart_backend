package com.minutemart.quickcommerce.inventory.internal.entity;

import com.minutemart.quickcommerce.inventory.internal.enums.TransferAction;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferStatus;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import com.minutemart.quickcommerce.store.events.ReplenishmentRequestApprovedEvent;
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

@Entity
@Table(name = "stock_transfer", schema = "inventory")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StockTransfer {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "transfer_number", nullable = false, length = 40)
    private String transferNumber;

    @Column(name = "replenishment_request_id", nullable = false)
    private UUID replenishmentRequestId;

    @Column(name = "request_number", nullable = false, length = 40)
    private String requestNumber;

    @Column(name = "request_version", nullable = false)
    private long requestVersion;

    @Column(name = "warehouse_id", nullable = false)
    private UUID warehouseId;

    @Column(name = "store_id", nullable = false)
    private UUID storeId;

    @Column(name = "source_location_id", nullable = false)
    private UUID sourceLocationId;

    @Column(name = "destination_location_id", nullable = false)
    private UUID destinationLocationId;

    @Column(name = "priority", nullable = false, length = 16)
    private String priority;

    @Column(name = "approved_by", nullable = false)
    private UUID approvedBy;

    @Column(name = "approved_at", nullable = false)
    private Instant approvedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private TransferStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "dispatched_at")
    private Instant dispatchedAt;

    @Column(name = "received_at")
    private Instant receivedAt;

    @Version
    private long version;

    public StockTransfer(ReplenishmentRequestApprovedEvent event, UUID source, UUID destination) {
        transferNumber = "TR-" + UUID.randomUUID();
        replenishmentRequestId = event.requestId();
        requestNumber = event.requestNumber();
        requestVersion = event.requestVersion();
        warehouseId = event.warehouseId();
        storeId = event.storeId();
        sourceLocationId = source;
        destinationLocationId = destination;
        priority = event.priority();
        approvedBy = event.reviewedBy();
        approvedAt = event.reviewedAt();
        status = TransferStatus.PENDING;
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    public void requireVersion(long expected) {
        if (expected != version) {
            throw new TransferException(TransferError.TRANSFER_STALE);
        }
    }

    public void record(TransferStatus next, TransferAction action) {
        status = next;
        var now = Instant.now();
        updatedAt = now.isAfter(updatedAt) ? now : updatedAt.plusNanos(1000);
        if (action == TransferAction.DISPATCHED && dispatchedAt == null) {
            dispatchedAt = updatedAt;
        }
        if (action != TransferAction.PUTAWAY && (next == TransferStatus.RECEIVED || next == TransferStatus.CLOSED_WITH_LOSS)) {
            receivedAt = updatedAt;
        }
    }
}
