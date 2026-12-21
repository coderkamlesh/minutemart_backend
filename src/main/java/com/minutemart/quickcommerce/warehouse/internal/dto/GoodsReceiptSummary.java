package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.GoodsReceipt;
import com.minutemart.quickcommerce.warehouse.internal.enums.GoodsReceiptStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record GoodsReceiptSummary(
        UUID id, String grnNumber, UUID purchaseOrderId, UUID warehouseId, UUID receivedBy,
        Instant receivedAt, GoodsReceiptStatus status, long version) {

    public static GoodsReceiptSummary from(GoodsReceipt row) {
        return GoodsReceiptSummary.builder()
                .id(row.getId())
                .grnNumber(row.getGrnNumber())
                .purchaseOrderId(row.getPurchaseOrderId())
                .warehouseId(row.getWarehouseId())
                .receivedBy(row.getReceivedBy())
                .receivedAt(row.getReceivedAt())
                .status(row.getStatus())
                .version(row.getVersion())
                .build();
    }
}
