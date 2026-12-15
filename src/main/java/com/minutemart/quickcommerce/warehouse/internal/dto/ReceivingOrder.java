package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrder;
import com.minutemart.quickcommerce.warehouse.internal.enums.PurchaseOrderStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record ReceivingOrder(
        UUID id, UUID warehouseId, String purchaseOrderNumber, UUID sellerId, String legalName,
        PurchaseOrderStatus status, Instant expectedDeliveryAt, long version) {

    public static ReceivingOrder from(PurchaseOrder row) {
        return ReceivingOrder.builder()
                .id(row.getId())
                .warehouseId(row.getWarehouseId())
                .purchaseOrderNumber(row.getPurchaseOrderNumber())
                .sellerId(row.getSellerId())
                .legalName(row.getLegalName())
                .status(row.getStatus())
                .expectedDeliveryAt(row.getExpectedDeliveryAt())
                .version(row.getVersion())
                .build();
    }
}
