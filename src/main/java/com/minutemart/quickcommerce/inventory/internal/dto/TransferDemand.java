package com.minutemart.quickcommerce.inventory.internal.dto;

import com.minutemart.quickcommerce.inventory.internal.entity.StockTransferItem;
import java.util.UUID;
import lombok.Builder;

@Builder
public record TransferDemand(
        UUID id,
        UUID transferId,
        UUID requestItemId,
        int lineNumber,
        UUID skuId,
        String storageType,
        long requestedQuantity,
        long approvedQuantity) {
    public static TransferDemand from(StockTransferItem row) {
        return TransferDemand.builder()
                .id(row.getId())
                .transferId(row.getTransferId())
                .requestItemId(row.getRequestItemId())
                .lineNumber(row.getLineNumber())
                .skuId(row.getSkuId())
                .storageType(row.getStorageType())
                .requestedQuantity(row.getRequestedQuantity())
                .approvedQuantity(row.getApprovedQuantity())
                .build();
    }
}
