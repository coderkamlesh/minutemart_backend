package com.minutemart.quickcommerce.payment.internal.service;

import com.minutemart.quickcommerce.payment.api.MockPaymentApi;
import com.minutemart.quickcommerce.payment.api.PaymentApi.AttemptStatus;
import com.minutemart.quickcommerce.payment.api.PaymentApi.PaymentState;
import com.minutemart.quickcommerce.payment.api.PaymentApi;
import com.minutemart.quickcommerce.payment.internal.dto.GatewayPayment;
import com.minutemart.quickcommerce.payment.internal.dto.GatewayRefund;
import com.minutemart.quickcommerce.payment.internal.dto.VerifiedOutcome;
import com.minutemart.quickcommerce.payment.internal.entity.PaymentAttempt;
import com.minutemart.quickcommerce.payment.internal.enums.PaymentError;
import com.minutemart.quickcommerce.payment.internal.enums.PaymentOutcome;
import com.minutemart.quickcommerce.payment.internal.exception.PaymentException;
import com.minutemart.quickcommerce.payment.internal.gateway.MockPaymentGateway;
import com.minutemart.quickcommerce.payment.internal.gateway.PaymentGateway.Charge;
import com.minutemart.quickcommerce.payment.internal.gateway.PaymentGateway.ChargeStatus;
import com.minutemart.quickcommerce.payment.internal.gateway.PaymentGateway.RefundStatus;
import com.minutemart.quickcommerce.payment.internal.repository.PaymentAttemptRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("(dev | test) & !prod & !production")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class MockPaymentService implements MockPaymentApi {
    private final PaymentApi payments;
    private final PaymentAttemptRepository attempts;
    private final MockPaymentGateway gateway;
    private final PaymentReconciliation reconciliation;
    private final MockCallbackHandler callbacks;

    @Override
    public Simulation simulate(UUID orderId, UUID attemptId, Scenario scenario, UUID refundId) {
        var state = payments.findByOrderId(orderId).orElseThrow(this::mismatch);
        var attempt = attempt(state, attemptId);
        if (!gateway.provider().equals(attempt.getProvider())) {
            throw mismatch();
        }
        var terms = state.terms();
        var request = new GatewayPayment(orderId, attemptId, terms.amount(), terms.currency(), terms.expiresAt());
        var charge = scenario == Scenario.LOOKUP && attempt.getStatus() == AttemptStatus.UNKNOWN
                ? gateway.getPaymentStatus(attemptId) : gateway.createPayment(request);
        attempt.requireReference(gateway.provider(), charge.reference());
        if (attempt.getStatus() == AttemptStatus.CAPTURED) {
            charge = gateway.resolve(attemptId, ChargeStatus.CAPTURED);
        } else if (attempt.getStatus() == AttemptStatus.FAILED && charge.status() == ChargeStatus.PENDING) {
            charge = gateway.resolve(attemptId, ChargeStatus.FAILED);
        }

        String refundStatus = null;
        if (scenario == Scenario.REFUND_SUCCESS || scenario == Scenario.REFUND_FAILURE) {
            refundStatus = refund(state, request, charge, refundId, scenario).name();
        } else {
            if (refundId != null) {
                throw new PaymentException(PaymentError.PAYMENT_INVALID);
            }
            simulateCharge(request, attempt, scenario);
        }
        return new Simulation(scenario, attempt(state, attemptId).result(), refundStatus);
    }

    private void simulateCharge(GatewayPayment request, PaymentAttempt attempt, Scenario scenario) {
        UUID id = request.attemptId();
        switch (scenario) {
            case PENDING -> {
                if (attempt.getStatus() != AttemptStatus.PENDING) {
                    throw mismatch();
                }
                return;
            }
            case TIMEOUT -> {
                if (!attempt.unresolved()) {
                    throw mismatch();
                }
                // The provider accepted the charge, but the response never reached the application.
                gateway.resolve(id, ChargeStatus.CAPTURED);
                reconciliation.markUnknown(request.orderId(), id);
                return;
            }
            case SUCCESS -> gateway.resolve(id, ChargeStatus.CAPTURED);
            case FAILURE -> gateway.resolve(id, ChargeStatus.FAILED);
            case LATE_SUCCESS -> {
                if (attempt.getStatus() != AttemptStatus.FAILED && attempt.getStatus() != AttemptStatus.CAPTURED
                        && request.expiresAt().isAfter(Instant.now())) {
                    throw new PaymentException(PaymentError.PAYMENT_CONFLICT);
                }
                gateway.resolve(id, ChargeStatus.CAPTURED);
            }
            case DUPLICATE_CALLBACK -> {
                if (attempt.getStatus() != AttemptStatus.CAPTURED && attempt.getStatus() != AttemptStatus.FAILED) {
                    throw mismatch();
                }
            }
            case LOOKUP -> { /* Read the last provider outcome without a second charge. */ }
            default -> throw new PaymentException(PaymentError.PAYMENT_INVALID);
        }
        var charge = gateway.getPaymentStatus(id);
        if (charge.status() == ChargeStatus.PENDING) {
            return;
        }
        var outcome = charge.status() == ChargeStatus.CAPTURED ? PaymentOutcome.CAPTURED : PaymentOutcome.FAILED;
        deliver(request, charge, outcome, null);
    }

    private RefundStatus refund(PaymentState state, GatewayPayment request, Charge charge, UUID id, Scenario scenario) {
        var refund = state.refunds().stream()
                .filter(row -> row.refundId().equals(id) && row.attemptId().equals(request.attemptId()))
                .findFirst().orElseThrow(this::mismatch);
        if (charge.status() != ChargeStatus.CAPTURED) {
            throw mismatch();
        }
        if (refund.completed()) {
            return RefundStatus.SUCCEEDED;
        }
        gateway.createRefund(new GatewayRefund(id, request.attemptId(), charge.captureReference(),
                request.amount(), request.currency()));
        gateway.resolveRefund(id, scenario == Scenario.REFUND_SUCCESS ? RefundStatus.SUCCEEDED : RefundStatus.FAILED);
        var reversal = gateway.getRefundStatus(id);
        if (reversal.status() == RefundStatus.SUCCEEDED) {
            deliver(request, charge, PaymentOutcome.REFUNDED, reversal.reference());
        }
        return reversal.status();
    }

    private void deliver(GatewayPayment payment, Charge charge, PaymentOutcome outcome, String refundReference) {
        var event = VerifiedOutcome.builder().orderId(payment.orderId()).attemptId(payment.attemptId())
                .provider(gateway.provider()).providerReference(charge.reference())
                .eventId(outcome.name() + ":" + payment.attemptId()).outcome(outcome)
                .amount(payment.amount()).currency(payment.currency()).captureReference(charge.captureReference())
                .refundReference(refundReference).build();
        callbacks.accept(event, gateway.sign(MockCallbackHandler.body(event)));
    }

    private PaymentAttempt attempt(PaymentState state, UUID id) {
        return attempts.findByPaymentIdAndId(state.paymentId(), id).orElseThrow(this::mismatch);
    }

    private PaymentException mismatch() {
        return new PaymentException(PaymentError.PAYMENT_MISMATCH);
    }
}
