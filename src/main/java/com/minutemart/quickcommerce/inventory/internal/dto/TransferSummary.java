package com.minutemart.quickcommerce.inventory.internal.dto;

import com.minutemart.quickcommerce.inventory.internal.entity.StockTransfer;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record TransferSummary(
        UUID id,
        String transferNumber,
        UUID replenishmentRequestId,
        String requestNumber,
        long requestVersion,
        UUID warehouseId,
        UUID storeId,
        UUID sourceLocationId,
        UUID destinationLocationId,
        String priority,
        UUID approvedBy,
        Instant approvedAt,
        TransferStatus status,
        Instant createdAt,
        Instant updatedAt,
        Instant dispatchedAt,
        Instant receivedAt,
        long version) {
    public static TransferSummary from(StockTransfer row) {
        return TransferSummary.builder()
                .id(row.getId())
                .transferNumber(row.getTransferNumber())
                .replenishmentRequestId(row.getReplenishmentRequestId())
                .requestNumber(row.getRequestNumber())
                .requestVersion(row.getRequestVersion())
                .warehouseId(row.getWarehouseId())
                .storeId(row.getStoreId())
                .sourceLocationId(row.getSourceLocationId())
                .destinationLocationId(row.getDestinationLocationId())
                .priority(row.getPriority())
                .approvedBy(row.getApprovedBy())
                .approvedAt(row.getApprovedAt())
                .status(row.getStatus())
                .createdAt(row.getCreatedAt())
                .updatedAt(row.getUpdatedAt())
                .dispatchedAt(row.getDispatchedAt())
                .receivedAt(row.getReceivedAt())
                .version(row.getVersion())
                .build();
    }
}
