package com.minutemart.quickcommerce.payment.internal.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record GatewayPayment(UUID orderId, UUID attemptId, BigDecimal amount, String currency, Instant expiresAt) {}
