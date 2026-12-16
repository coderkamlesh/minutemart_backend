package com.minutemart.quickcommerce.payment.internal.service;

import com.minutemart.quickcommerce.payment.api.PaymentApi;
import com.minutemart.quickcommerce.payment.internal.enums.PaymentError;
import com.minutemart.quickcommerce.payment.internal.exception.PaymentException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PaymentService implements PaymentApi {
    private final PaymentTransactions transactions;

    @Override
    public Attempt startPayment(UUID orderId, BigDecimal amount, String currency, String operationKey, Instant expiresAt) {
        validate(orderId, operationKey);
        if (amount == null || amount.signum() < 0 || !"INR".equals(currency) || expiresAt == null) {
            throw new PaymentException(PaymentError.PAYMENT_INVALID);
        }
        BigDecimal total;
        try {
            total = amount.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException invalid) {
            throw new PaymentException(PaymentError.PAYMENT_INVALID);
        }
        if (total.precision() > 21) {
            throw new PaymentException(PaymentError.PAYMENT_INVALID);
        }
        var deadline = expiresAt.truncatedTo(ChronoUnit.MICROS);
        try {
            return transactions.start(orderId, total, currency, operationKey, deadline);
        } catch (DataIntegrityViolationException race) {
            // Two first requests can see no row to lock. Re-read the winner in a fresh transaction.
            return transactions.start(orderId, total, currency, operationKey, deadline);
        }
    }

    @Override
    public Optional<PaymentState> findByOrderId(UUID orderId) {
        return transactions.state(orderId);
    }

    @Override
    public RefundResult requestRefund(UUID orderId, String operationKey) {
        validate(orderId, operationKey);
        return transactions.refund(orderId, operationKey);
    }

    private static void validate(UUID orderId, String key) {
        if (orderId == null || key == null || key.isBlank() || key.length() > 100) {
            throw new PaymentException(PaymentError.PAYMENT_INVALID);
        }
    }
}
