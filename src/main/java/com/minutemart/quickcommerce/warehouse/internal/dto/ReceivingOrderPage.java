package com.minutemart.quickcommerce.warehouse.internal.dto;

import java.util.List;

public record ReceivingOrderPage(List<ReceivingOrder> orders, int page, int size, long totalElements) {
}
