package com.minutemart.quickcommerce.inventory.internal.entity;

import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "transfer_dispatch_item", schema = "inventory")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TransferDispatchItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "dispatch_id", nullable = false)
    private UUID dispatchId;

    @Column(name = "allocation_id", nullable = false)
    private UUID allocationId;

    @Column(name = "bin_id", nullable = false)
    private UUID binId;

    @Column(name = "quantity", nullable = false)
    private long quantity;

    @Column(name = "volume_m3", nullable = false, precision = 38, scale = 15)
    private BigDecimal volumeM3;

    @Column(name = "received_quantity", nullable = false)
    private long receivedQuantity;

    @Column(name = "damaged_quantity", nullable = false)
    private long damagedQuantity;

    @Column(name = "shortage_quantity", nullable = false)
    private long shortageQuantity;

    public TransferDispatchItem(UUID dispatchId, StockTransferAllocation allocation, UUID binId, BigDecimal packVolume) {
        this.dispatchId = dispatchId;
        allocationId = allocation.getId();
        this.binId = binId;
        quantity = allocation.getQuantity();
        volumeM3 = packVolume.multiply(BigDecimal.valueOf(quantity));
    }

    public long outstanding() {
        return quantity - receivedQuantity - shortageQuantity;
    }

    public void account(long good, long damaged, long shortage) {
        long remaining = outstanding();
        if (good < 0 || damaged < 0 || shortage < 0 || good > remaining || damaged > remaining - good
                || shortage > remaining - good - damaged || good + damaged + shortage == 0) {
            throw new TransferException(TransferError.TRANSFER_INVALID_QUANTITY);
        }
        receivedQuantity += good + damaged;
        damagedQuantity += damaged;
        shortageQuantity += shortage;
    }

    public void reopen(long packs) {
        if (packs <= 0 || packs > shortageQuantity) {
            throw new TransferException(TransferError.TRANSFER_INVALID_QUANTITY);
        }
        shortageQuantity -= packs;
    }
}
