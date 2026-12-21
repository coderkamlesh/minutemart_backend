package com.minutemart.quickcommerce.warehouse.internal.dto;

import java.util.List;

public record PurchaseOrderPage(List<PurchaseOrderSummary> orders, int page, int size, long totalElements) {
}
