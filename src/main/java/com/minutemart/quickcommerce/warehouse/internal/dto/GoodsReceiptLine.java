package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.GoodsReceiptItem;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Builder;

@Builder
public record GoodsReceiptLine(
        UUID id, int lineNumber, UUID purchaseOrderItemId, UUID skuId, String batchNumber,
        LocalDate manufacturedAt, LocalDate expiryDate, int receivedQuantity, int acceptedQuantity,
        int rejectedQuantity) {

    public static GoodsReceiptLine from(GoodsReceiptItem row) {
        return GoodsReceiptLine.builder()
                .id(row.getId())
                .lineNumber(row.getLineNumber())
                .purchaseOrderItemId(row.getPurchaseOrderItemId())
                .skuId(row.getSkuId())
                .batchNumber(row.getBatchNumber())
                .manufacturedAt(row.getManufacturedAt())
                .expiryDate(row.getExpiryDate())
                .receivedQuantity(row.getReceivedQuantity())
                .acceptedQuantity(row.getAcceptedQuantity())
                .rejectedQuantity(row.getRejectedQuantity())
                .build();
    }
}
