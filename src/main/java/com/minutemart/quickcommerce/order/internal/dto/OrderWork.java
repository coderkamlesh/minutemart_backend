package com.minutemart.quickcommerce.order.internal.dto;

import com.minutemart.quickcommerce.order.internal.enums.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record OrderWork(UUID orderId, UUID claimId, OrderStatus status, UUID reservationId,
                        UUID storeId, Instant expiresAt, BigDecimal total, String currency,
                        boolean cartPending, UUID customerId, UUID cartId, long revision) {
}
