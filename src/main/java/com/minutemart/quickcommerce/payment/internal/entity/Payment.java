package com.minutemart.quickcommerce.payment.internal.entity;

import com.minutemart.quickcommerce.payment.internal.enums.PaymentError;
import com.minutemart.quickcommerce.payment.internal.exception.PaymentException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "payment", schema = "payment")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "order_id", updatable = false)
    private UUID orderId;
    @Column(name = "amount", updatable = false)
    private BigDecimal amount;
    @Column(name = "currency", updatable = false)
    private String currency;
    @Column(name = "expires_at", updatable = false)
    private Instant expiresAt;
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    public Payment(UUID orderId, BigDecimal amount, String currency, Instant expiresAt) {
        this.orderId = orderId;
        this.amount = amount;
        this.currency = currency;
        this.expiresAt = expiresAt;
        createdAt = Instant.now();
    }

    public void requireTerms(BigDecimal amount, String currency, Instant deadline) {
        if (this.amount.compareTo(amount) != 0 || !this.currency.equals(currency) || !expiresAt.equals(deadline)) {
            throw new PaymentException(PaymentError.PAYMENT_CONFLICT);
        }
    }

    public boolean expired() {
        return !expiresAt.isAfter(Instant.now());
    }
}
