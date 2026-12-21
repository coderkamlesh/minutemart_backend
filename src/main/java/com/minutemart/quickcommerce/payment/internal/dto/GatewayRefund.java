package com.minutemart.quickcommerce.payment.internal.dto;

import java.math.BigDecimal;
import java.util.UUID;
import lombok.Builder;

@Builder
public record GatewayRefund(UUID refundId, UUID attemptId, String captureReference, BigDecimal amount, String currency) {}
