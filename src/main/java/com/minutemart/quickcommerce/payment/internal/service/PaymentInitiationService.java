package com.minutemart.quickcommerce.payment.internal.service;

import com.minutemart.quickcommerce.payment.api.PaymentApi.AttemptStatus;
import com.minutemart.quickcommerce.payment.api.PaymentApi;
import com.minutemart.quickcommerce.payment.api.PaymentInitiationApi;
import com.minutemart.quickcommerce.payment.internal.dto.GatewayPayment;
import com.minutemart.quickcommerce.payment.internal.enums.PaymentError;
import com.minutemart.quickcommerce.payment.internal.exception.PaymentException;
import com.minutemart.quickcommerce.payment.internal.gateway.PaymentGateway;
import com.minutemart.quickcommerce.payment.internal.repository.PaymentAttemptRepository;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("(dev | test) & !prod & !production")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PaymentInitiationService implements PaymentInitiationApi {
    private final PaymentApi payments;
    private final PaymentGateway gateway;
    private final PaymentAttemptRepository attempts;
    private final PaymentReconciliation reconciliation;

    @Override
    public Started initiate(UUID orderId, PaymentApi.PaymentTerms terms, String operationKey) {
        if (terms.amount().signum() <= 0) {
            throw new PaymentException(PaymentError.PAYMENT_INVALID);
        }
        var attempt = payments.startPayment(orderId, terms.amount(), terms.currency(), operationKey, terms.expiresAt());
        var saved = attempts.findByPaymentIdAndId(attempt.paymentId(), attempt.attemptId()).orElseThrow();
        if (saved.getProviderReference() != null) {
            if (!gateway.provider().equals(saved.getProvider())) {
                throw new PaymentException(PaymentError.PAYMENT_MISMATCH);
            }
            return new Started(saved.result(), saved.getProvider(), saved.getProviderReference());
        }
        var command = new GatewayPayment(orderId, attempt.attemptId(), terms.amount(), terms.currency(), terms.expiresAt());
        var result = saved.getStatus() == AttemptStatus.UNKNOWN
                ? gateway.getPaymentStatus(attempt.attemptId()) : gateway.createPayment(command);
        reconciliation.bind(orderId, attempt.attemptId(), gateway.provider(), result.reference());
        return new Started(attempt, gateway.provider(), result.reference());
    }
}
