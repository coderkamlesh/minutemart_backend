package com.minutemart.quickcommerce.warehouse.internal.entity;

import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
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
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "supplier_return_item", schema = "warehouse")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SupplierReturnItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "supplier_return_id", nullable = false, updatable = false)
    private UUID supplierReturnId;

    @Column(name = "goods_receipt_item_id", nullable = false, updatable = false)
    private UUID goodsReceiptItemId;

    @Column(name = "purchase_order_item_id", nullable = false, updatable = false)
    private UUID purchaseOrderItemId;

    @Column(name = "sku_id", nullable = false, updatable = false)
    private UUID skuId;

    @Column(nullable = false, updatable = false)
    private int quantity;

    @Column(nullable = false, updatable = false, length = 500)
    private String reason;

    @Column(name = "replaced_quantity", nullable = false)
    private int replacedQuantity;

    @Column(name = "credited_quantity", nullable = false)
    private int creditedQuantity;

    public SupplierReturnItem(UUID returnId, GoodsReceiptItem item, int quantity, String reason) {
        item.reserveReturn(quantity);
        supplierReturnId = returnId;
        goodsReceiptItemId = item.getId();
        purchaseOrderItemId = item.getPurchaseOrderItemId();
        skuId = item.getSkuId();
        this.quantity = quantity;
        this.reason = reason.strip();
    }

    public int remainingQuantity() {
        return quantity - replacedQuantity - creditedQuantity;
    }

    public void replace(GoodsReceiptItem batch, int packs) {
        requireAvailable(packs);
        if (!purchaseOrderItemId.equals(batch.getPurchaseOrderItemId()) || !skuId.equals(batch.getSkuId())
                || goodsReceiptItemId.equals(batch.getId())) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.RETURN_REPLACEMENT_INVALID);
        }
        batch.linkReplacement(packs);
        replacedQuantity += packs;
    }

    public void credit(int packs) {
        requireAvailable(packs);
        creditedQuantity += packs;
    }

    private void requireAvailable(int packs) {
        if (packs <= 0 || packs > remainingQuantity()) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.RETURN_QUANTITY_INVALID);
        }
    }
}
