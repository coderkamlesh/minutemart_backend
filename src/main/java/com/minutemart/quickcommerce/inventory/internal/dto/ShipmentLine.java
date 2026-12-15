package com.minutemart.quickcommerce.inventory.internal.dto;

import com.minutemart.quickcommerce.inventory.internal.entity.TransferDispatchItem;
import java.util.UUID;
import lombok.Builder;

@Builder
public record ShipmentLine(
        UUID id,
        UUID dispatchId,
        UUID allocationId,
        UUID binId,
        long quantity,
        long receivedQuantity,
        long damagedQuantity,
        long shortageQuantity,
        long inTransit) {
    public static ShipmentLine from(TransferDispatchItem row) {
        return ShipmentLine.builder()
                .id(row.getId())
                .dispatchId(row.getDispatchId())
                .allocationId(row.getAllocationId())
                .binId(row.getBinId())
                .quantity(row.getQuantity())
                .receivedQuantity(row.getReceivedQuantity())
                .damagedQuantity(row.getDamagedQuantity())
                .shortageQuantity(row.getShortageQuantity())
                .inTransit(row.outstanding())
                .build();
    }
}
