package com.minutemart.quickcommerce.inventory.internal.dto;

import com.minutemart.quickcommerce.inventory.internal.entity.StockTransferStatusHistory;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferAction;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record TransferChange(
        UUID id,
        UUID transferId,
        long transferVersion,
        TransferAction action,
        TransferStatus previousStatus,
        TransferStatus newStatus,
        UUID referenceId,
        UUID changedBy,
        Instant changedAt) {
    public static TransferChange from(StockTransferStatusHistory row) {
        return TransferChange.builder()
                .id(row.getId())
                .transferId(row.getTransferId())
                .transferVersion(row.getTransferVersion())
                .action(row.getAction())
                .previousStatus(row.getPreviousStatus())
                .newStatus(row.getNewStatus())
                .referenceId(row.getReferenceId())
                .changedBy(row.getChangedBy())
                .changedAt(row.getChangedAt())
                .build();
    }
}
