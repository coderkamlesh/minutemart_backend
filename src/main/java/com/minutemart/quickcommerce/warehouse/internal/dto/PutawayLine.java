package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.PutawayItem;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.Builder;

@Builder
public record PutawayLine(
        UUID id, int lineNumber, UUID goodsReceiptItemId, UUID binId, int quantity,
        BigDecimal packVolumeM3) {

    public static PutawayLine from(PutawayItem row) {
        return PutawayLine.builder()
                .id(row.getId())
                .lineNumber(row.getLineNumber())
                .goodsReceiptItemId(row.getGoodsReceiptItemId())
                .binId(row.getBinId())
                .quantity(row.getQuantity())
                .packVolumeM3(row.getPackVolumeM3())
                .build();
    }
}
