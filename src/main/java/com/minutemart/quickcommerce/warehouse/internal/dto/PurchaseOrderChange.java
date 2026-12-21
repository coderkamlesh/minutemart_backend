package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrderStatusHistory;
import com.minutemart.quickcommerce.warehouse.internal.enums.PurchaseOrderStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record PurchaseOrderChange(
        long orderVersion, PurchaseOrderStatus previousStatus, PurchaseOrderStatus newStatus,
        String reason, UUID changedBy, Instant changedAt) {

    public static PurchaseOrderChange from(PurchaseOrderStatusHistory row) {
        return PurchaseOrderChange.builder()
                .orderVersion(row.getOrderVersion())
                .previousStatus(row.getPreviousStatus())
                .newStatus(row.getNewStatus())
                .reason(row.getReason())
                .changedBy(row.getChangedBy())
                .changedAt(row.getChangedAt())
                .build();
    }
}
