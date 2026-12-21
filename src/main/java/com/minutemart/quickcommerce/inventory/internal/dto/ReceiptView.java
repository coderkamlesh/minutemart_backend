package com.minutemart.quickcommerce.inventory.internal.dto;

import com.minutemart.quickcommerce.inventory.internal.entity.TransferReceipt;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record ReceiptView(
        UUID id,
        UUID dispatchId,
        UUID receivedBy,
        Instant receivedAt) {
    public static ReceiptView from(TransferReceipt row) {
        return ReceiptView.builder()
                .id(row.getId())
                .dispatchId(row.getDispatchId())
                .receivedBy(row.getReceivedBy())
                .receivedAt(row.getReceivedAt())
                .build();
    }
}
