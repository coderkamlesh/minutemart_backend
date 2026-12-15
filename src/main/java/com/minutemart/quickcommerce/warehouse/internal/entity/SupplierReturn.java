package com.minutemart.quickcommerce.warehouse.internal.entity;

import com.minutemart.quickcommerce.warehouse.internal.enums.SupplierReturnStatus;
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
@Table(name = "supplier_return", schema = "warehouse")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SupplierReturn {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "warehouse_id", nullable = false, updatable = false)
    private UUID warehouseId;

    @Column(name = "seller_id", nullable = false, updatable = false)
    private UUID sellerId;

    @Column(name = "purchase_order_id", nullable = false, updatable = false)
    private UUID purchaseOrderId;

    @Column(name = "goods_receipt_id", nullable = false, updatable = false)
    private UUID goodsReceiptId;

    @Column(name = "return_number", nullable = false, updatable = false, length = 40)
    private String returnNumber;

    @Column(name = "idempotency_key", nullable = false, updatable = false, length = 100)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, updatable = false, length = 64)
    private String requestHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private SupplierReturnStatus status;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_by", nullable = false)
    private UUID updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "dispatched_at")
    private Instant dispatchedAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Version
    private long version;

    public SupplierReturn(GoodsReceipt receipt, UUID sellerId, String key, String hash, UUID actor) {
        warehouseId = receipt.getWarehouseId();
        goodsReceiptId = receipt.getId();
        purchaseOrderId = receipt.getPurchaseOrderId();
        this.sellerId = sellerId;
        returnNumber = "RTN-" + UUID.randomUUID();
        idempotencyKey = key;
        requestHash = hash;
        status = SupplierReturnStatus.READY_FOR_DISPATCH;
        createdBy = actor;
        touch(actor);
        createdAt = updatedAt;
    }

    public void requireSameRequest(String hash) {
        if (!requestHash.equals(hash)) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.RETURN_KEY_CONFLICT);
        }
    }

    public void dispatch(UUID actor) {
        requireStatus(SupplierReturnStatus.READY_FOR_DISPATCH);
        status = SupplierReturnStatus.DISPATCHED;
        touch(actor);
        dispatchedAt = updatedAt;
    }

    public void cancel(UUID actor) {
        requireStatus(SupplierReturnStatus.READY_FOR_DISPATCH);
        status = SupplierReturnStatus.CANCELLED;
        touch(actor);
    }

    public void requireDispatched() {
        requireStatus(SupplierReturnStatus.DISPATCHED);
    }

    public void recordSettlement(List<SupplierReturnItem> items, UUID actor) {
        requireDispatched();
        touch(actor);
        if (!items.isEmpty() && items.stream().allMatch(item -> item.remainingQuantity() == 0)) {
            status = SupplierReturnStatus.RESOLVED;
            resolvedAt = updatedAt;
        }
    }

    private void requireStatus(SupplierReturnStatus expected) {
        if (status != expected) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.RETURN_TRANSITION_INVALID);
        }
    }

    private void touch(UUID actor) {
        updatedBy = actor;
        updatedAt = Instant.now();
    }
}
