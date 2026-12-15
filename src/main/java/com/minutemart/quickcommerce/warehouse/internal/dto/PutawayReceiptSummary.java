package com.minutemart.quickcommerce.warehouse.internal.dto;

import java.math.BigDecimal;
import java.util.List;
import lombok.Builder;

public record PutawayReceiptSummary(GoodsReceiptSummary receipt, List<Batch> batches) {
    @Builder
    public record Batch(GoodsReceiptLine item, String skuName, String storageType,
            int allocatedQuantity, int remainingQuantity, BigDecimal packVolumeM3, boolean expired) {
    }
}
