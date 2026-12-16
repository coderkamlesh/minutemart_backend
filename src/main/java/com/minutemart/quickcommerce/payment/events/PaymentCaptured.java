package com.minutemart.quickcommerce.payment.events;

import java.util.UUID;
import lombok.Builder;

@Builder
public record PaymentCaptured(UUID eventId, UUID orderId, UUID paymentId, UUID attemptId, boolean accepted) {
}
