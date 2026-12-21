package com.minutemart.quickcommerce.warehouse.internal.dto;

import java.util.List;

public record GoodsReceiptPage(List<GoodsReceiptSummary> receipts, int page, int size, long totalElements) {
}
