package com.minutemart.quickcommerce.warehouse.internal.dto;

import java.util.List;

public record GoodsReceiptDetails(GoodsReceiptSummary receipt, List<GoodsReceiptLine> items) {
}
