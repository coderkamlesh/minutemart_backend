package com.minutemart.quickcommerce.warehouse.internal.entity;

import com.minutemart.quickcommerce.seller.api.ProcurementSnapshot;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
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
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "purchase_order_item", schema = "warehouse")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PurchaseOrderItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "purchase_order_id", nullable = false, updatable = false)
    private UUID purchaseOrderId;

    @Column(name = "line_number", nullable = false, updatable = false)
    private int lineNumber;

    @Column(name = "sku_id", nullable = false, updatable = false)
    private UUID skuId;

    @Column(name = "seller_listing_id", nullable = false, updatable = false)
    private UUID sellerListingId;

    @Column(name = "listing_version", nullable = false, updatable = false)
    private long listingVersion;

    @Column(name = "sku_code", nullable = false, updatable = false, length = 64)
    private String skuCode;

    @Column(name = "sku_name", nullable = false, updatable = false, length = 200)
    private String skuName;

    @Column(name = "seller_sku_code", nullable = false, updatable = false, length = 80)
    private String sellerSkuCode;

    @Column(name = "pack_quantity", nullable = false, updatable = false, precision = 10, scale = 3)
    private BigDecimal packQuantity;

    @Column(name = "pack_length_cm", precision = 8, scale = 3)
    private BigDecimal packLengthCm;

    @Column(name = "pack_width_cm", precision = 8, scale = 3)
    private BigDecimal packWidthCm;

    @Column(name = "pack_height_cm", precision = 8, scale = 3)
    private BigDecimal packHeightCm;

    @Column(name = "unit_of_measure", nullable = false, updatable = false, length = 16)
    private String unitOfMeasure;

    @Column(name = "storage_type", nullable = false, updatable = false, length = 16)
    private String storageType;

    @Column(nullable = false, updatable = false)
    private boolean perishable;

    @Column(name = "minimum_order_quantity", nullable = false, updatable = false)
    private int minimumOrderQuantity;

    @Column(name = "lead_time_days", nullable = false, updatable = false)
    private int leadTimeDays;

    @Column(name = "ordered_quantity", nullable = false, updatable = false)
    private int orderedQuantity;

    @Column(name = "received_quantity", nullable = false)
    private int receivedQuantity;

    @Column(name = "accepted_quantity", nullable = false)
    private int acceptedQuantity;

    @Column(name = "rejected_quantity", nullable = false)
    private int rejectedQuantity;

    @Column(name = "credited_quantity", nullable = false)
    private int creditedQuantity;

    @Column(name = "unit_cost", nullable = false, updatable = false, precision = 16, scale = 2)
    private BigDecimal unitCost;

    @Column(name = "line_amount", nullable = false, updatable = false, precision = 26, scale = 2)
    private BigDecimal lineAmount;

    @Column(name = "tax_amount", nullable = false, updatable = false, precision = 26, scale = 2)
    private BigDecimal taxAmount;

    public PurchaseOrderItem(UUID purchaseOrderId, int lineNumber, ProcurementSnapshot.Item item) {
        this.purchaseOrderId = purchaseOrderId;
        this.lineNumber = lineNumber;
        skuId = item.skuId();
        sellerListingId = item.listingId();
        listingVersion = item.listingVersion();
        skuCode = item.skuCode();
        skuName = item.skuName();
        sellerSkuCode = item.sellerSkuCode();
        packQuantity = item.packQuantity();
        packLengthCm = item.packLengthCm();
        packWidthCm = item.packWidthCm();
        packHeightCm = item.packHeightCm();
        unitOfMeasure = item.unitOfMeasure();
        storageType = item.storageType();
        perishable = item.perishable();
        minimumOrderQuantity = item.minimumOrderQuantity();
        leadTimeDays = item.leadTimeDays();
        orderedQuantity = item.orderedQuantity();
        unitCost = item.unitSupplyPrice();
        lineAmount = item.lineAmount();
        taxAmount = BigDecimal.ZERO;
    }

    public void captureMissingDimensions(BigDecimal length, BigDecimal width, BigDecimal height) {
        if (packLengthCm == null) {
            packLengthCm = length;
            packWidthCm = width;
            packHeightCm = height;
        }
    }

    public int remainingToReceive() {
        return orderedQuantity - creditedQuantity - (receivedQuantity - rejectedQuantity);
    }

    public void receive(int quantity) {
        if (quantity <= 0 || quantity > remainingToReceive() || quantity > Integer.MAX_VALUE - receivedQuantity) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.RECEIPT_QUANTITY_INVALID);
        }
        receivedQuantity += quantity;
    }

    public void applyInspection(GoodsReceiptItem batch) {
        if (!id.equals(batch.getPurchaseOrderItemId()) || !batch.isInspected()
                || batch.getReceivedQuantity() > receivedQuantity - acceptedQuantity - rejectedQuantity
                || batch.getAcceptedQuantity() > orderedQuantity - creditedQuantity - acceptedQuantity) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.INSPECTION_QUANTITY_INVALID);
        }
        acceptedQuantity += batch.getAcceptedQuantity();
        rejectedQuantity += batch.getRejectedQuantity();
    }

    public void credit(int quantity, BigDecimal amount) {
        if (quantity <= 0 || quantity > remainingToReceive() || quantity > rejectedQuantity - creditedQuantity
                || unitCost.multiply(BigDecimal.valueOf(quantity)).compareTo(amount) != 0) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.RETURN_CREDIT_INVALID);
        }
        creditedQuantity += quantity;
    }

    public boolean isSettled() {
        return acceptedQuantity == orderedQuantity - creditedQuantity;
    }

    public boolean isFullyAccepted() {
        return acceptedQuantity == orderedQuantity;
    }
}
