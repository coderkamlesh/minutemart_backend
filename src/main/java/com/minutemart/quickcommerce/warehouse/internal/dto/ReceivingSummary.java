package com.minutemart.quickcommerce.warehouse.internal.dto;

import java.util.List;

public record ReceivingSummary(ReceivingOrder order, List<ReceivingLine> items) {
}
