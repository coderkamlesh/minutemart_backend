package com.minutemart.quickcommerce.payment.internal.dto;

import com.minutemart.quickcommerce.payment.internal.enums.PaymentError;
import com.minutemart.quickcommerce.payment.internal.enums.PaymentOutcome;
import com.minutemart.quickcommerce.payment.internal.exception.PaymentException;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.Builder;

/** Trusted internal input only, after provider authentication or authoritative lookup. */
@Builder
public record VerifiedOutcome(UUID orderId, UUID attemptId, String provider, String providerReference,
                              String eventId, PaymentOutcome outcome, BigDecimal amount, String currency,
                              String captureReference, String refundReference) {
    public VerifiedOutcome {
        if (orderId == null || attemptId == null || outcome == null || amount == null || amount.signum() <= 0
                || currency == null || !valid(provider, 64) || !valid(providerReference, 200)
                || !valid(eventId, 200)
                || (outcome == PaymentOutcome.FAILED ? captureReference != null : !valid(captureReference, 200))
                || (outcome == PaymentOutcome.REFUNDED ? !valid(refundReference, 200) : refundReference != null)) {
            throw new PaymentException(PaymentError.PAYMENT_INVALID);
        }
    }

    private static boolean valid(String value, int limit) {
        return value != null && !value.isBlank() && value.length() <= limit;
    }
}
