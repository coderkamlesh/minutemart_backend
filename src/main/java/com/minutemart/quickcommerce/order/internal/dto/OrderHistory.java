package com.minutemart.quickcommerce.order.internal.dto;

import com.minutemart.quickcommerce.order.internal.enums.OrderStatus;
import com.minutemart.quickcommerce.order.internal.enums.RefundStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderHistory(UUID orderId, RefundStatus refundStatus, List<Entry> timeline) {
    public OrderHistory {
        timeline = List.copyOf(timeline);
    }

    public record Entry(OrderStatus status, Instant occurredAt) {}
}
