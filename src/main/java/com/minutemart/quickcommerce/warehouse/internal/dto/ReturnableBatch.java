package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.GoodsReceiptItem;
import java.util.UUID;
import lombok.Builder;

@Builder
public record ReturnableBatch(
        UUID id, UUID goodsReceiptId, UUID purchaseOrderItemId, UUID skuId, String batchNumber,
        int rejectedQuantity, int returnableQuantity) {

    public static ReturnableBatch from(GoodsReceiptItem row) {
        return ReturnableBatch.builder()
                .id(row.getId())
                .goodsReceiptId(row.getGoodsReceiptId())
                .purchaseOrderItemId(row.getPurchaseOrderItemId())
                .skuId(row.getSkuId())
                .batchNumber(row.getBatchNumber())
                .rejectedQuantity(row.getRejectedQuantity())
                .returnableQuantity(row.returnableQuantity())
                .build();
    }
}
