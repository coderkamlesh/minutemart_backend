package com.minutemart.quickcommerce.warehouse.internal.entity;

import com.minutemart.quickcommerce.warehouse.internal.enums.GoodsReceiptStatus;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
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
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "goods_receipt", schema = "warehouse")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GoodsReceipt {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "grn_number", nullable = false, updatable = false, length = 40)
    private String grnNumber;

    @Column(name = "idempotency_key", nullable = false, updatable = false, length = 100)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, updatable = false, length = 64)
    private String requestHash;

    @Column(name = "purchase_order_id", nullable = false, updatable = false)
    private UUID purchaseOrderId;

    @Column(name = "warehouse_id", nullable = false, updatable = false)
    private UUID warehouseId;

    @Column(name = "received_by", nullable = false, updatable = false)
    private UUID receivedBy;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private GoodsReceiptStatus status;

    @Version
    private long version;

    public GoodsReceipt(UUID warehouseId, UUID orderId, UUID actor, String key, String hash) {
        this.warehouseId = warehouseId;
        purchaseOrderId = orderId;
        receivedBy = actor;
        grnNumber = "GRN-" + UUID.randomUUID();
        idempotencyKey = key;
        requestHash = hash;
        receivedAt = Instant.now();
        status = GoodsReceiptStatus.PENDING_INSPECTION;
    }

    public void requireMatchingRequest(String hash) {
        if (!requestHash.equals(hash)) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.RECEIPT_KEY_CONFLICT);
        }
    }

    public void updateInspectionStatus(List<GoodsReceiptItem> items) {
        if (items.isEmpty() || items.stream().anyMatch(item -> !id.equals(item.getGoodsReceiptId()))) {
            throw new WarehouseException(HttpStatus.BAD_REQUEST, WarehouseErrorCode.INSPECTION_ITEM_INVALID);
        }
        if (items.stream().anyMatch(item -> !item.isInspected())) {
            status = GoodsReceiptStatus.PARTIALLY_INSPECTED;
        } else if (items.stream().allMatch(item -> item.getRejectedQuantity() == 0)) {
            status = GoodsReceiptStatus.ACCEPTED;
        } else if (items.stream().allMatch(item -> item.getAcceptedQuantity() == 0)) {
            status = GoodsReceiptStatus.REJECTED;
        } else {
            status = GoodsReceiptStatus.PARTIALLY_ACCEPTED;
        }
    }
}
