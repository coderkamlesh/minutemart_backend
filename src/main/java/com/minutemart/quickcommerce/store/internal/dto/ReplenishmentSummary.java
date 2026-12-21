package com.minutemart.quickcommerce.store.internal.dto;

import com.minutemart.quickcommerce.store.internal.entity.ReplenishmentRequest;
import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentPriority;
import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record ReplenishmentSummary(
        UUID id,
        String requestNumber,
        UUID storeId,
        UUID warehouseId,
        ReplenishmentStatus status,
        ReplenishmentPriority priority,
        UUID requestedBy,
        Instant requestedAt,
        Instant submittedAt,
        UUID reviewedBy,
        Instant reviewedAt,
        String reviewReason,
        UUID updatedBy,
        Instant updatedAt,
        long version) {
    public static ReplenishmentSummary from(ReplenishmentRequest row) {
        return ReplenishmentSummary.builder()
                .id(row.getId())
                .requestNumber(row.getRequestNumber())
                .storeId(row.getStoreId())
                .warehouseId(row.getWarehouseId())
                .status(row.getStatus())
                .priority(row.getPriority())
                .requestedBy(row.getRequestedBy())
                .requestedAt(row.getRequestedAt())
                .submittedAt(row.getSubmittedAt())
                .reviewedBy(row.getReviewedBy())
                .reviewedAt(row.getReviewedAt())
                .reviewReason(row.getReviewReason())
                .updatedBy(row.getUpdatedBy())
                .updatedAt(row.getUpdatedAt())
                .version(row.getVersion())
                .build();
    }
}
