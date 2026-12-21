package com.minutemart.quickcommerce.payment.internal.service;

import com.minutemart.quickcommerce.payment.api.PaymentApi.Attempt;
import com.minutemart.quickcommerce.payment.api.PaymentApi.AttemptStatus;
import com.minutemart.quickcommerce.payment.api.PaymentApi.PaymentState;
import com.minutemart.quickcommerce.payment.api.PaymentApi.PaymentTerms;
import com.minutemart.quickcommerce.payment.api.PaymentApi.RefundResult;
import com.minutemart.quickcommerce.payment.internal.entity.Payment;
import com.minutemart.quickcommerce.payment.internal.entity.PaymentAttempt;
import com.minutemart.quickcommerce.payment.internal.entity.PaymentWebhook;
import com.minutemart.quickcommerce.payment.internal.enums.PaymentError;
import com.minutemart.quickcommerce.payment.internal.exception.PaymentException;
import com.minutemart.quickcommerce.payment.internal.repository.PaymentAttemptRepository;
import com.minutemart.quickcommerce.payment.internal.repository.PaymentRepository;
import com.minutemart.quickcommerce.payment.internal.repository.PaymentWebhookRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PaymentTransactions {
    private final PaymentRepository payments;
    private final PaymentAttemptRepository attempts;
    private final PaymentWebhookRepository deliveries;
    private final RefundService refunds;

    Attempt start(UUID orderId, BigDecimal amount, String currency, String key, Instant deadline) {
        var payment = payments.lockByOrderId(orderId).orElseGet(() ->
                payments.saveAndFlush(new Payment(orderId, amount, currency, deadline)));
        payment.requireTerms(amount, currency, deadline);
        return open(payment, key);
    }

    private Attempt open(Payment payment, String key) {
        var previous = attempts.findAllByPaymentIdOrderByCreatedAtAsc(payment.getId());
        for (var attempt : previous) {
            if (key.equals(attempt.getOperationKey())) {
                return attempt.result();
            }
        }
        if (payment.expired()) {
            throw new PaymentException(PaymentError.PAYMENT_EXPIRED);
        }
        if (previous.stream().anyMatch(PaymentAttempt::unresolved)) {
            throw new PaymentException(PaymentError.PAYMENT_UNRESOLVED);
        }
        if (previous.stream().anyMatch(a -> a.getStatus() != AttemptStatus.FAILED)) {
            throw new PaymentException(PaymentError.PAYMENT_CONFLICT);
        }
        return attempts.save(new PaymentAttempt(payment, key)).result();
    }

    Optional<PaymentState> state(UUID orderId) {
        return payments.lockByOrderId(orderId).map(payment -> new PaymentState(payment.getId(),
                new PaymentTerms(payment.getAmount(), payment.getCurrency(), payment.getExpiresAt()),
                deliveries.findByPaymentIdAndPrimaryCaptureTrue(payment.getId()).map(PaymentWebhook::getAttemptId),
                attempts.findAllByPaymentIdOrderByCreatedAtAsc(payment.getId()).stream()
                        .map(PaymentAttempt::result).toList(),
                refunds.results(payment.getId())));
    }

    RefundResult refund(UUID orderId, String key) {
        var payment = payments.lockByOrderId(orderId)
                .orElseThrow(() -> new PaymentException(PaymentError.PAYMENT_CONFLICT));
        var capture = deliveries.findByPaymentIdAndPrimaryCaptureTrue(payment.getId())
                .orElseThrow(() -> new PaymentException(PaymentError.PAYMENT_CONFLICT));
        return refunds.request(payment, capture, key);
    }
}
