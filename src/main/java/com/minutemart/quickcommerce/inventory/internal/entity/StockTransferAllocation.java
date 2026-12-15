package com.minutemart.quickcommerce.inventory.internal.entity;

import com.minutemart.quickcommerce.inventory.internal.enums.AllocationStatus;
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
@Table(name = "stock_transfer_allocation", schema = "inventory")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StockTransferAllocation {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "transfer_item_id", nullable = false)
    private UUID transferItemId;

    @Column(name = "stock_id", nullable = false)
    private UUID stockId;

    @Column(name = "quantity", nullable = false)
    private long quantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private AllocationStatus status;

    @Column(name = "allocated_at", nullable = false)
    private Instant allocatedAt;

    public StockTransferAllocation(UUID itemId, UUID stockId, long quantity) {
        transferItemId = itemId;
        this.stockId = stockId;
        this.quantity = quantity;
        status = AllocationStatus.RESERVED;
        allocatedAt = Instant.now();
    }

    public void dispatch() {
        requireReserved();
        status = AllocationStatus.DISPATCHED;
    }

    public void release() {
        requireReserved();
        status = AllocationStatus.RELEASED;
    }

    private void requireReserved() {
        if (status != AllocationStatus.RESERVED) {
            throw new TransferException(TransferError.TRANSFER_INVALID_STATE);
        }
    }
}
