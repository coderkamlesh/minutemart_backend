package com.minutemart.quickcommerce.order.internal.dto;

import com.minutemart.quickcommerce.order.internal.enums.OrderStatus;
import java.time.Instant;
import java.util.UUID;

public record OrderResponse(UUID orderId, OrderStatus status, Instant expiresAt) {
}
