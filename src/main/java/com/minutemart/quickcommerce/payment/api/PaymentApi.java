package com.minutemart.quickcommerce.payment.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.Builder;

/** Internal order orchestration only. The caller owns authorization and the hold deadline. */
public interface PaymentApi {
    enum AttemptStatus { PENDING, UNKNOWN, FAILED, CAPTURED, NO_PAYMENT_REQUIRED }
    enum RefundReason { ORDER_REQUEST, EXTRA_CAPTURE, LATE_CAPTURE }

    record Attempt(UUID paymentId, UUID attemptId, AttemptStatus status) {}
    record RefundResult(UUID refundId, UUID attemptId, RefundReason reason, boolean completed) {}
    record PaymentTerms(BigDecimal amount, String currency, Instant expiresAt) {}

    @Builder
    record PaymentState(UUID paymentId, PaymentTerms terms, Optional<UUID> acceptedAttemptId,
                        List<Attempt> attempts, List<RefundResult> refunds) {
        public PaymentState {
            attempts = List.copyOf(attempts);
            refunds = List.copyOf(refunds);
        }
    }

    Attempt startPayment(UUID orderId, BigDecimal amount, String currency, String operationKey, Instant expiresAt);

    Optional<PaymentState> findByOrderId(UUID orderId);

    /** Full refund of the single accepted capture. */
    RefundResult requestRefund(UUID orderId, String operationKey);
}
