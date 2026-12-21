package com.minutemart.quickcommerce.payment.internal.service;

import com.minutemart.quickcommerce.payment.internal.dto.VerifiedOutcome;
import com.minutemart.quickcommerce.payment.internal.enums.PaymentError;
import com.minutemart.quickcommerce.payment.internal.exception.PaymentException;
import com.minutemart.quickcommerce.payment.internal.gateway.PaymentGateway;
import java.nio.charset.StandardCharsets;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("(dev | test) & !prod & !production")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class MockCallbackHandler {
    private final PaymentGateway gateway;
    private final PaymentReconciliation reconciliation;

    static byte[] body(VerifiedOutcome outcome) {
        // Internal mock wire format. No HTTP request is deserialized into a trusted outcome.
        return outcome.toString().getBytes(StandardCharsets.UTF_8);
    }

    void accept(VerifiedOutcome outcome, String signature) {
        if (!gateway.provider().equals(outcome.provider()) || !gateway.verifyWebhook(body(outcome), signature)) {
            throw new PaymentException(PaymentError.PAYMENT_MISMATCH);
        }
        reconciliation.apply(outcome);
    }
}
