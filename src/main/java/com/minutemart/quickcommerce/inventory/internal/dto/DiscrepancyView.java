package com.minutemart.quickcommerce.inventory.internal.dto;

import com.minutemart.quickcommerce.inventory.internal.entity.TransferDiscrepancy;
import com.minutemart.quickcommerce.inventory.internal.enums.DiscrepancyType;
import com.minutemart.quickcommerce.inventory.internal.enums.Resolution;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record DiscrepancyView(
        UUID id,
        UUID receiptItemId,
        DiscrepancyType type,
        long quantity,
        Resolution resolution,
        String reason,
        UUID resolvedBy,
        Instant resolvedAt) {
    public static DiscrepancyView from(TransferDiscrepancy row) {
        return DiscrepancyView.builder()
                .id(row.getId())
                .receiptItemId(row.getReceiptItemId())
                .type(row.getType())
                .quantity(row.getQuantity())
                .resolution(row.getResolution())
                .reason(row.getReason())
                .resolvedBy(row.getResolvedBy())
                .resolvedAt(row.getResolvedAt())
                .build();
    }
}
