package com.minutemart.quickcommerce.inventory.internal.entity;

import com.minutemart.quickcommerce.store.events.ReplenishmentRequestApprovedEvent;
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
@Table(name = "stock_transfer_item", schema = "inventory")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StockTransferItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "transfer_id", nullable = false)
    private UUID transferId;

    @Column(name = "request_item_id", nullable = false)
    private UUID requestItemId;

    @Column(name = "line_number", nullable = false)
    private int lineNumber;

    @Column(name = "sku_id", nullable = false)
    private UUID skuId;

    @Column(name = "storage_type", nullable = false, length = 16)
    private String storageType;

    @Column(name = "requested_quantity", nullable = false)
    private long requestedQuantity;

    @Column(name = "approved_quantity", nullable = false)
    private long approvedQuantity;

    public StockTransferItem(UUID transferId, ReplenishmentRequestApprovedEvent.Line line) {
        this.transferId = transferId;
        requestItemId = line.requestItemId();
        lineNumber = line.lineNumber();
        skuId = line.skuId();
        storageType = line.storageType();
        requestedQuantity = line.requestedQuantity();
        approvedQuantity = line.approvedQuantity();
    }

    public ReplenishmentRequestApprovedEvent.Line authorization() {
        return ReplenishmentRequestApprovedEvent.Line.builder()
                .requestItemId(requestItemId).lineNumber(lineNumber).skuId(skuId).storageType(storageType)
                .requestedQuantity(requestedQuantity).approvedQuantity(approvedQuantity).build();
    }
}
