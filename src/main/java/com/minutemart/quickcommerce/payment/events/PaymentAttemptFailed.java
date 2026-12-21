package com.minutemart.quickcommerce.payment.events;

import java.util.UUID;

public record PaymentAttemptFailed(UUID eventId, UUID orderId, UUID paymentId, UUID attemptId) {
}
