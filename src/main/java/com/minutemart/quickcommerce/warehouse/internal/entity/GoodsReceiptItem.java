package com.minutemart.quickcommerce.warehouse.internal.entity;

import com.minutemart.quickcommerce.warehouse.internal.dto.CreateGoodsReceiptRequest;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "goods_receipt_item", schema = "warehouse")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GoodsReceiptItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "goods_receipt_id", nullable = false, updatable = false)
    private UUID goodsReceiptId;

    @Column(name = "line_number", nullable = false, updatable = false)
    private int lineNumber;

    @Column(name = "purchase_order_item_id", nullable = false, updatable = false)
    private UUID purchaseOrderItemId;

    @Column(name = "sku_id", nullable = false, updatable = false)
    private UUID skuId;

    @Column(name = "batch_number", nullable = false, updatable = false, length = 80)
    private String batchNumber;

    @Column(name = "manufactured_at", updatable = false)
    private LocalDate manufacturedAt;

    @Column(name = "expiry_date", updatable = false)
    private LocalDate expiryDate;

    @Column(name = "received_quantity", nullable = false, updatable = false)
    private int receivedQuantity;

    @Column(name = "accepted_quantity", nullable = false)
    private int acceptedQuantity;

    @Column(name = "rejected_quantity", nullable = false)
    private int rejectedQuantity;

    @Column(name = "allocated_quantity", nullable = false)
    private int allocatedQuantity;

    @Column(name = "return_quantity", nullable = false)
    private int returnQuantity;

    @Column(name = "linked_replacement_quantity", nullable = false)
    private int linkedReplacementQuantity;

    public GoodsReceiptItem(GoodsReceipt receipt, int lineNumber, PurchaseOrderItem item,
            CreateGoodsReceiptRequest.Line line) {
        goodsReceiptId = receipt.getId();
        this.lineNumber = lineNumber;
        purchaseOrderItemId = item.getId();
        skuId = item.getSkuId();
        batchNumber = line.batchNumber();
        manufacturedAt = line.manufacturedAt();
        expiryDate = line.expiryDate();
        receivedQuantity = line.receivedQuantity();
        validateDates(item.isPerishable(), receipt.getReceivedAt().atZone(ZoneId.of("Asia/Kolkata")).toLocalDate());
    }

    private void validateDates(boolean perishable, LocalDate today) {
        if ((perishable && expiryDate == null)
                || (manufacturedAt != null && manufacturedAt.isAfter(today))
                || (expiryDate != null && expiryDate.isBefore(today))
                || (manufacturedAt != null && expiryDate != null && !expiryDate.isAfter(manufacturedAt))) {
            throw new WarehouseException(HttpStatus.BAD_REQUEST, WarehouseErrorCode.RECEIPT_DATES_INVALID);
        }
    }

    public int returnableQuantity() {
        return rejectedQuantity - returnQuantity;
    }

    public void reserveReturn(int quantity) {
        if (quantity <= 0 || quantity > returnableQuantity()) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.RETURN_QUANTITY_INVALID);
        }
        returnQuantity += quantity;
    }

    public void releaseReturn(int quantity) {
        if (quantity <= 0 || quantity > returnQuantity) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.RETURN_QUANTITY_INVALID);
        }
        returnQuantity -= quantity;
    }

    public void linkReplacement(int quantity) {
        if (quantity <= 0 || quantity > acceptedQuantity - linkedReplacementQuantity) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.RETURN_REPLACEMENT_INVALID);
        }
        linkedReplacementQuantity += quantity;
    }

    public int remainingToAllocate() {
        return acceptedQuantity - allocatedQuantity;
    }

    public void requireAllocatable(int quantity, LocalDate today) {
        if (expiryDate != null && expiryDate.isBefore(today)) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.PUTAWAY_BATCH_EXPIRED);
        }
        if (quantity <= 0 || quantity > remainingToAllocate()) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.PUTAWAY_QUANTITY_INVALID);
        }
    }

    public void allocate(int quantity, LocalDate today) {
        requireAllocatable(quantity, today);
        allocatedQuantity += quantity;
    }

    public boolean isInspected() {
        return acceptedQuantity > 0 || rejectedQuantity > 0;
    }

    public QualityInspection inspect(int accepted, int rejected, String reason, UUID inspector, Instant inspectedAt) {
        var inspectionDate = inspectedAt.atZone(ZoneId.of("Asia/Kolkata")).toLocalDate();
        if (isInspected()) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.INSPECTION_ALREADY_RECORDED);
        }
        if (accepted < 0 || rejected < 0 || (long) accepted + rejected != receivedQuantity) {
            throw new WarehouseException(HttpStatus.BAD_REQUEST, WarehouseErrorCode.INSPECTION_QUANTITY_INVALID);
        }
        if (accepted > 0 && expiryDate != null && expiryDate.isBefore(inspectionDate)) {
            throw new WarehouseException(HttpStatus.BAD_REQUEST, WarehouseErrorCode.INSPECTION_EXPIRED);
        }
        if (rejected > 0 && (reason == null || reason.isBlank())) {
            throw new WarehouseException(HttpStatus.BAD_REQUEST, WarehouseErrorCode.INSPECTION_REASON_REQUIRED);
        }
        acceptedQuantity = accepted;
        rejectedQuantity = rejected;
        return new QualityInspection(this, reason, inspector, inspectedAt);
    }
}
