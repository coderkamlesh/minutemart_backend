package com.minutemart.quickcommerce.inventory.internal.dto;

import com.minutemart.quickcommerce.inventory.internal.entity.TransferReceiptItem;
import java.util.UUID;
import lombok.Builder;

@Builder
public record ReceiptLine(
        UUID id,
        UUID receiptId,
        UUID dispatchItemId,
        long acceptedQuantity,
        long damagedQuantity,
        long shortageQuantity,
        String reason) {
    public static ReceiptLine from(TransferReceiptItem row) {
        return ReceiptLine.builder()
                .id(row.getId())
                .receiptId(row.getReceiptId())
                .dispatchItemId(row.getDispatchItemId())
                .acceptedQuantity(row.getAcceptedQuantity())
                .damagedQuantity(row.getDamagedQuantity())
                .shortageQuantity(row.getShortageQuantity())
                .reason(row.getReason())
                .build();
    }
}
