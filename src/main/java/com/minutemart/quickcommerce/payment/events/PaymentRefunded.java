package com.minutemart.quickcommerce.payment.events;

import java.util.UUID;
import lombok.Builder;

@Builder
public record PaymentRefunded(UUID eventId, UUID orderId, UUID paymentId, UUID attemptId, UUID refundId) {
}
