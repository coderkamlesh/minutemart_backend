package com.minutemart.quickcommerce.payment.internal.entity;

import com.minutemart.quickcommerce.payment.api.PaymentApi.Attempt;
import com.minutemart.quickcommerce.payment.api.PaymentApi.AttemptStatus;
import com.minutemart.quickcommerce.payment.internal.enums.PaymentError;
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
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "payment_attempt", schema = "payment")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaymentAttempt {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "payment_id", updatable = false)
    private UUID paymentId;
    @Column(name = "operation_key", updatable = false)
    private String operationKey;
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private AttemptStatus status;
    @Column(name = "provider")
    private String provider;
    @Column(name = "provider_reference")
    private String providerReference;
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    public PaymentAttempt(Payment payment, String operationKey) {
        paymentId = payment.getId();
        this.operationKey = operationKey;
        status = payment.getAmount().signum() == 0 ? AttemptStatus.NO_PAYMENT_REQUIRED : AttemptStatus.PENDING;
        createdAt = Instant.now();
    }

    public Attempt result() {
        return new Attempt(paymentId, id, status);
    }

    public boolean unresolved() {
        return status == AttemptStatus.PENDING || status == AttemptStatus.UNKNOWN;
    }

    public void bind(String provider, String reference) {
        if (this.provider != null) {
            requireReference(provider, reference);
        } else if (unresolved()) {
            this.provider = provider;
            providerReference = reference;
        } else {
            throw new PaymentException(PaymentError.PAYMENT_CONFLICT);
        }
    }

    public void requireReference(String provider, String reference) {
        if (!provider.equals(this.provider) || !reference.equals(providerReference)) {
            throw new PaymentException(PaymentError.PAYMENT_MISMATCH);
        }
    }

    public void markUnknown() {
        if (unresolved()) {
            status = AttemptStatus.UNKNOWN;
        }
    }

    public boolean fail() {
        if (!unresolved()) {
            return false;
        }
        status = AttemptStatus.FAILED;
        return true;
    }

    public void capture() {
        if (provider == null) {
            throw new PaymentException(PaymentError.PAYMENT_MISMATCH);
        }
        status = AttemptStatus.CAPTURED;
    }
}
