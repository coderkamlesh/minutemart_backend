package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturn;
import com.minutemart.quickcommerce.warehouse.internal.enums.SupplierReturnStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record SupplierReturnSummary(
        UUID id, UUID warehouseId, UUID sellerId, UUID purchaseOrderId, UUID goodsReceiptId,
        String returnNumber, SupplierReturnStatus status, UUID createdBy, Instant createdAt,
        UUID updatedBy, Instant updatedAt, Instant dispatchedAt, Instant resolvedAt, long version) {

    public static SupplierReturnSummary from(SupplierReturn row) {
        return SupplierReturnSummary.builder()
                .id(row.getId())
                .warehouseId(row.getWarehouseId())
                .sellerId(row.getSellerId())
                .purchaseOrderId(row.getPurchaseOrderId())
                .goodsReceiptId(row.getGoodsReceiptId())
                .returnNumber(row.getReturnNumber())
                .status(row.getStatus())
                .createdBy(row.getCreatedBy())
                .createdAt(row.getCreatedAt())
                .updatedBy(row.getUpdatedBy())
                .updatedAt(row.getUpdatedAt())
                .dispatchedAt(row.getDispatchedAt())
                .resolvedAt(row.getResolvedAt())
                .version(row.getVersion())
                .build();
    }
}
