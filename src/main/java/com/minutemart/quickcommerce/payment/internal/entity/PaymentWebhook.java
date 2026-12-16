package com.minutemart.quickcommerce.payment.internal.entity;

import com.minutemart.quickcommerce.payment.internal.dto.VerifiedOutcome;
import com.minutemart.quickcommerce.payment.internal.enums.PaymentError;
import com.minutemart.quickcommerce.payment.internal.enums.PaymentOutcome;
import com.minutemart.quickcommerce.payment.internal.exception.PaymentException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "payment_webhook", schema = "payment")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentWebhook {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "payment_id", updatable = false)
    private UUID paymentId;
    @Column(name = "attempt_id", updatable = false)
    private UUID attemptId;
    @Column(name = "provider", updatable = false)
    private String provider;
    @Column(name = "event_id", updatable = false)
    private String eventId;
    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", updatable = false)
    private PaymentOutcome outcome;
    @Column(name = "capture_reference", updatable = false)
    private String captureReference;
    @Column(name = "refund_reference", updatable = false)
    private String refundReference;
    @Column(name = "applied", updatable = false)
    private boolean applied;
    @Column(name = "primary_capture", updatable = false)
    private boolean primaryCapture;
    @Column(name = "received_at", updatable = false)
    private Instant receivedAt;

    public PaymentWebhook(UUID paymentId, VerifiedOutcome input, boolean applied, boolean primaryCapture) {
        this.paymentId = paymentId;
        attemptId = input.attemptId();
        provider = input.provider();
        eventId = input.eventId();
        outcome = input.outcome();
        captureReference = input.captureReference();
        refundReference = input.refundReference();
        this.applied = applied;
        this.primaryCapture = primaryCapture;
        receivedAt = Instant.now();
    }

    public void requireSameDelivery(VerifiedOutcome input) {
        if (!attemptId.equals(input.attemptId()) || outcome != input.outcome()
                || !Objects.equals(captureReference, input.captureReference())
                || !Objects.equals(refundReference, input.refundReference())) {
            throw new PaymentException(PaymentError.PAYMENT_MISMATCH);
        }
    }
}
