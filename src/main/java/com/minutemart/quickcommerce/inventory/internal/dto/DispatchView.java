package com.minutemart.quickcommerce.inventory.internal.dto;

import com.minutemart.quickcommerce.inventory.internal.entity.TransferDispatch;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record DispatchView(
        UUID id,
        UUID transferId,
        UUID dispatchedBy,
        Instant dispatchedAt) {
    public static DispatchView from(TransferDispatch row) {
        return DispatchView.builder()
                .id(row.getId())
                .transferId(row.getTransferId())
                .dispatchedBy(row.getDispatchedBy())
                .dispatchedAt(row.getDispatchedAt())
                .build();
    }
}
