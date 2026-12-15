package com.minutemart.quickcommerce.warehouse.internal.dto;

import java.util.List;

public record InspectionSummary(GoodsReceiptSummary receipt, List<Batch> batches) {
    public record Batch(GoodsReceiptLine item, InspectionDetails inspection) {
    }
}
