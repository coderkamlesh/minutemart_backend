package com.minutemart.quickcommerce.store.internal.dto;

import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.store.internal.entity.ReplenishmentRequestItem;
import java.util.UUID;
import lombok.Builder;

@Builder
public record ReplenishmentLine(
        UUID id,
        int lineNumber,
        UUID skuId,
        String skuCode,
        String skuName,
        StorageType storageType,
        long requestedQuantity,
        Long approvedQuantity,
        String decisionReason) {
    public static ReplenishmentLine from(ReplenishmentRequestItem row) {
        return ReplenishmentLine.builder()
                .id(row.getId())
                .lineNumber(row.getLineNumber())
                .skuId(row.getSkuId())
                .skuCode(row.getSkuCode())
                .skuName(row.getSkuName())
                .storageType(row.getStorageType())
                .requestedQuantity(row.getRequestedQuantity())
                .approvedQuantity(row.getApprovedQuantity())
                .decisionReason(row.getDecisionReason())
                .build();
    }
}
