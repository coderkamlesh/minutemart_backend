package com.minutemart.quickcommerce.store.internal.dto;

import com.minutemart.quickcommerce.store.internal.entity.ReplenishmentRequestStatusHistory;
import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record ReplenishmentChange(
        long requestVersion,
        ReplenishmentStatus previousStatus,
        ReplenishmentStatus newStatus,
        String reason,
        UUID changedBy,
        Instant changedAt) {
    public static ReplenishmentChange from(ReplenishmentRequestStatusHistory row) {
        return ReplenishmentChange.builder()
                .requestVersion(row.getRequestVersion())
                .previousStatus(row.getPreviousStatus())
                .newStatus(row.getNewStatus())
                .reason(row.getReason())
                .changedBy(row.getChangedBy())
                .changedAt(row.getChangedAt())
                .build();
    }
}
