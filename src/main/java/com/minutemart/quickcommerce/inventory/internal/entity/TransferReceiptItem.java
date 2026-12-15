package com.minutemart.quickcommerce.inventory.internal.entity;

import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "transfer_receipt_item", schema = "inventory")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TransferReceiptItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "receipt_id", nullable = false)
    private UUID receiptId;

    @Column(name = "dispatch_item_id", nullable = false)
    private UUID dispatchItemId;

    @Column(name = "accepted_quantity", nullable = false)
    private long acceptedQuantity;

    @Column(name = "damaged_quantity", nullable = false)
    private long damagedQuantity;

    @Column(name = "shortage_quantity", nullable = false)
    private long shortageQuantity;

    @Column(name = "reason", length = 500)
    private String reason;

    public TransferReceiptItem(UUID receiptId, UUID dispatchItemId, long accepted, long damaged, long shortage,
            String reason) {
        if ((damaged > 0 || shortage > 0) && (reason == null || reason.isBlank())) {
            throw new TransferException(TransferError.TRANSFER_REASON);
        }
        this.receiptId = receiptId;
        this.dispatchItemId = dispatchItemId;
        acceptedQuantity = accepted;
        damagedQuantity = damaged;
        shortageQuantity = shortage;
        this.reason = reason == null ? null : reason.strip();
    }
}
