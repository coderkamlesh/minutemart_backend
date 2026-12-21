package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrder;
import com.minutemart.quickcommerce.warehouse.internal.enums.PurchaseOrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record PurchaseOrderSummary(
        UUID id, UUID warehouseId, String purchaseOrderNumber, UUID sellerId, Instant preparedAt,
        PurchaseOrderStatus status, String currency, BigDecimal subtotal, BigDecimal taxAmount,
        BigDecimal totalAmount, Instant orderedAt, Instant expectedDeliveryAt, UUID createdBy,
        UUID updatedBy, Instant updatedAt, long version) {

    public static PurchaseOrderSummary from(PurchaseOrder row) {
        return PurchaseOrderSummary.builder()
                .id(row.getId())
                .warehouseId(row.getWarehouseId())
                .purchaseOrderNumber(row.getPurchaseOrderNumber())
                .sellerId(row.getSellerId())
                .preparedAt(row.getPreparedAt())
                .status(row.getStatus())
                .currency(row.getCurrency())
                .subtotal(row.getSubtotal())
                .taxAmount(row.getTaxAmount())
                .totalAmount(row.getTotalAmount())
                .orderedAt(row.getOrderedAt())
                .expectedDeliveryAt(row.getExpectedDeliveryAt())
                .createdBy(row.getCreatedBy())
                .updatedBy(row.getUpdatedBy())
                .updatedAt(row.getUpdatedAt())
                .version(row.getVersion())
                .build();
    }
}
