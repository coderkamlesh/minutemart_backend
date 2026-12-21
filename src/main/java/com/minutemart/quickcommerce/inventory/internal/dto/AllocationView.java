package com.minutemart.quickcommerce.inventory.internal.dto;

import com.minutemart.quickcommerce.inventory.internal.entity.StockTransferAllocation;
import com.minutemart.quickcommerce.inventory.internal.enums.AllocationStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record AllocationView(
        UUID id,
        UUID transferItemId,
        UUID stockId,
        long quantity,
        AllocationStatus status,
        Instant allocatedAt,
        TransferLot lot) {
    public static AllocationView from(StockTransferAllocation row, TransferLot lot) {
        return AllocationView.builder()
                .id(row.getId())
                .transferItemId(row.getTransferItemId())
                .stockId(row.getStockId())
                .quantity(row.getQuantity())
                .status(row.getStatus())
                .allocatedAt(row.getAllocatedAt())
                .lot(lot)
                .build();
    }
}
