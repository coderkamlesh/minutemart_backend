package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.Putaway;
import com.minutemart.quickcommerce.warehouse.internal.enums.PutawayStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record PutawaySummary(
        UUID id, UUID goodsReceiptId, UUID warehouseId, PutawayStatus status, UUID completedBy,
        Instant completedAt) {

    public static PutawaySummary from(Putaway row) {
        return PutawaySummary.builder()
                .id(row.getId())
                .goodsReceiptId(row.getGoodsReceiptId())
                .warehouseId(row.getWarehouseId())
                .status(row.getStatus())
                .completedBy(row.getCompletedBy())
                .completedAt(row.getCompletedAt())
                .build();
    }
}
