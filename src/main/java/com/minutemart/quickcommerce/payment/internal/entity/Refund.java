package com.minutemart.quickcommerce.payment.internal.entity;

import com.minutemart.quickcommerce.payment.api.PaymentApi.RefundReason;
import com.minutemart.quickcommerce.payment.api.PaymentApi.RefundResult;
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
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "refund", schema = "payment")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Refund {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "payment_id", updatable = false)
    private UUID paymentId;
    @Column(name = "capture_id", updatable = false)
    private UUID captureId;
    @Column(name = "operation_key", updatable = false)
    private String operationKey;
    @Column(name = "amount", updatable = false)
    private BigDecimal amount;
    @Enumerated(EnumType.STRING)
    @Column(name = "reason", updatable = false)
    private RefundReason reason;
    @Column(name = "provider", updatable = false)
    private String provider;
    @Column(name = "refund_reference")
    private String refundReference;
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;
    @Column(name = "refunded_at")
    private Instant refundedAt;

    public Refund(Payment payment, PaymentWebhook capture, String operationKey, RefundReason reason) {
        if (!capture.isApplied() || !payment.getId().equals(capture.getPaymentId())
                || capture.getOutcome() != PaymentOutcome.CAPTURED) {
            throw new PaymentException(PaymentError.PAYMENT_MISMATCH);
        }
        paymentId = payment.getId();
        captureId = capture.getId();
        amount = payment.getAmount();
        provider = capture.getProvider();
        this.operationKey = operationKey;
        this.reason = reason;
        createdAt = Instant.now();
    }

    public boolean complete(String reference) {
        if (refundReference != null) {
            if (!refundReference.equals(reference)) {
                throw new PaymentException(PaymentError.PAYMENT_MISMATCH);
            }
            return false;
        }
        refundReference = reference;
        refundedAt = Instant.now();
        return true;
    }

    public RefundResult result(UUID attemptId) {
        return new RefundResult(id, attemptId, reason, refundedAt != null);
    }
}
