package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturnItem;
import java.util.UUID;
import lombok.Builder;

@Builder
public record SupplierReturnLine(
        UUID id, UUID supplierReturnId, UUID goodsReceiptItemId, UUID purchaseOrderItemId, UUID skuId,
        int quantity, String reason, int replacedQuantity, int creditedQuantity, int remainingQuantity) {

    public static SupplierReturnLine from(SupplierReturnItem row) {
        return SupplierReturnLine.builder()
                .id(row.getId())
                .supplierReturnId(row.getSupplierReturnId())
                .goodsReceiptItemId(row.getGoodsReceiptItemId())
                .purchaseOrderItemId(row.getPurchaseOrderItemId())
                .skuId(row.getSkuId())
                .quantity(row.getQuantity())
                .reason(row.getReason())
                .replacedQuantity(row.getReplacedQuantity())
                .creditedQuantity(row.getCreditedQuantity())
                .remainingQuantity(row.remainingQuantity())
                .build();
    }
}
