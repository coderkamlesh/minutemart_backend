package com.minutemart.quickcommerce.payment.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.payment.api.MockPaymentApi.Scenario;
import com.minutemart.quickcommerce.payment.api.MockPaymentApi;
import com.minutemart.quickcommerce.payment.api.PaymentApi.Attempt;
import com.minutemart.quickcommerce.payment.api.PaymentApi.AttemptStatus;
import com.minutemart.quickcommerce.payment.api.PaymentApi.RefundReason;
import com.minutemart.quickcommerce.payment.api.PaymentApi;
import com.minutemart.quickcommerce.payment.api.PaymentInitiationApi;
import com.minutemart.quickcommerce.payment.internal.dto.VerifiedOutcome;
import com.minutemart.quickcommerce.payment.internal.enums.PaymentError;
import com.minutemart.quickcommerce.payment.internal.enums.PaymentOutcome;
import com.minutemart.quickcommerce.payment.internal.exception.PaymentException;
import com.minutemart.quickcommerce.payment.internal.gateway.MockPaymentGateway;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("dev")
class PaymentIntegrationTests {
    @Autowired private PaymentApi payments;
    @Autowired private PaymentInitiationApi initiation;
    @Autowired private MockPaymentApi mock;
    @Autowired private MockPaymentGateway gateway;
    @Autowired private MockCallbackHandler callbacks;
    @Autowired private PaymentReconciliation reconciliation;
    @Autowired private NamedParameterJdbcTemplate db;

    private final UUID order = UUID.randomUUID();
    private final Instant deadline = Instant.now().plusSeconds(600);
    private final String provider = "test-" + order;
    private final BigDecimal amount = new BigDecimal("129.50");

    @AfterEach
    void cleanup() {
        var args = Map.of("orderId", order);
        db.update("""
                DELETE FROM payment.refund WHERE payment_id IN
                (SELECT id FROM payment.payment WHERE order_id = :orderId)
                """, args);
        db.update("""
                DELETE FROM payment.payment_webhook WHERE payment_id IN
                (SELECT id FROM payment.payment WHERE order_id = :orderId)
                """, args);
        db.update("""
                DELETE FROM payment.payment_attempt WHERE payment_id IN
                (SELECT id FROM payment.payment WHERE order_id = :orderId)
                """, args);
        db.update("DELETE FROM payment.payment WHERE order_id = :orderId", args);
    }

    @Test
    void mockInitiationReplaysAndSignedSuccessIsDeduplicated() {
        var started = initiate("first");
        var id = started.attempt().attemptId();
        assertThat(started.provider()).isEqualTo("MOCK");
        assertThat(initiate("first")).isEqualTo(started);
        assertThat(mock.simulate(order, id, Scenario.PENDING, null).attempt().status()).isEqualTo(AttemptStatus.PENDING);
        assertThat(mock.simulate(order, id, Scenario.SUCCESS, null).attempt().status()).isEqualTo(AttemptStatus.CAPTURED);
        mock.simulate(order, id, Scenario.DUPLICATE_CALLBACK, null);
        assertThat(state().acceptedAttemptId()).contains(id);
        assertThat(state().refunds()).isEmpty();
        assertThat(appliedCountForMock()).isEqualTo(1L);
    }

    @Test
    void timeoutRecoversThroughProviderLookupWithoutNewAttempt() {
        var id = initiate("first").attempt().attemptId();
        assertThat(mock.simulate(order, id, Scenario.TIMEOUT, null).attempt().status()).isEqualTo(AttemptStatus.UNKNOWN);
        assertThatThrownBy(() -> initiate("retry")).isInstanceOf(PaymentException.class);
        assertThat(mock.simulate(order, id, Scenario.LOOKUP, null).attempt().status()).isEqualTo(AttemptStatus.CAPTURED);
        assertThat(state().attempts()).hasSize(1);
        assertThat(state().acceptedAttemptId()).contains(id);
    }

    @Test
    void lateSuccessAfterRetryCreatesOneRefundAndFailureCanBeRetried() {
        var first = initiate("first").attempt().attemptId();
        mock.simulate(order, first, Scenario.FAILURE, null);
        var second = initiate("second").attempt().attemptId();
        mock.simulate(order, second, Scenario.SUCCESS, null);
        mock.simulate(order, first, Scenario.LATE_SUCCESS, null);
        assertThat(state().acceptedAttemptId()).contains(second);
        assertThat(state().refunds()).hasSize(1);
        var refund = state().refunds().getFirst();
        assertThatThrownBy(() -> mock.simulate(order, second, Scenario.REFUND_SUCCESS, refund.refundId()))
                .isInstanceOf(PaymentException.class);
        assertThat(mock.simulate(order, first, Scenario.REFUND_FAILURE, refund.refundId()).refundStatus())
                .isEqualTo("FAILED");
        assertThat(state().refunds().getFirst().completed()).isFalse();
        mock.simulate(order, first, Scenario.REFUND_SUCCESS, refund.refundId());
        mock.simulate(order, first, Scenario.REFUND_SUCCESS, refund.refundId());
        assertThat(state().refunds().getFirst().completed()).isTrue();
        assertThat(appliedCountForMock()).isEqualTo(4L);
    }

    @Test
    void mockRejectsForgedSignaturesAndUnrelatedAttempts() {
        var started = initiate("first");
        var id = started.attempt().attemptId();
        var outcome = VerifiedOutcome.builder().orderId(order).attemptId(id).provider("MOCK")
                .providerReference(started.providerReference()).eventId("mock:" + id)
                .outcome(PaymentOutcome.CAPTURED).amount(amount).currency("INR").captureReference("charge:" + id).build();
        var signature = gateway.sign(MockCallbackHandler.body(outcome));
        assertThat(gateway.verifyWebhook(new byte[] {1}, signature)).isFalse();
        assertThatThrownBy(() -> callbacks.accept(outcome, "0".repeat(64))).isInstanceOf(PaymentException.class);
        assertThatThrownBy(() -> mock.simulate(order, UUID.randomUUID(), Scenario.SUCCESS, null))
                .isInstanceOf(PaymentException.class);
        assertThatThrownBy(() -> mock.simulate(UUID.randomUUID(), id, Scenario.SUCCESS, null))
                .isInstanceOf(PaymentException.class);
        assertThat(state().acceptedAttemptId()).isEmpty();
        assertThat(appliedCountForMock()).isZero();
    }

    @Test
    void mockCannotSettleAnAttemptBoundToAnotherProvider() {
        var first = start("first");
        bind(first);
        assertThatThrownBy(() -> mock.simulate(order, first.attemptId(), Scenario.SUCCESS, null))
                .isInstanceOf(PaymentException.class);
        assertThat(state().attempts()).containsExactly(first);
    }

    private PaymentInitiationApi.Started initiate(String key) {
        return initiation.initiate(order, new PaymentApi.PaymentTerms(amount, "INR", deadline), key);
    }

    private Long appliedCountForMock() {
        return db.queryForObject("""
                SELECT count(*) FROM payment.payment_webhook
                WHERE payment_id = :id AND provider = 'MOCK' AND applied
                """, Map.of("id", state().paymentId()), Long.class);
    }

    @Test
    void sameOperationReplaysOnlyWithIdenticalTerms() {
        var attempt = start("first");
        assertThat(payments.startPayment(order, new BigDecimal("129.5"), "INR", "first", deadline))
                .isEqualTo(attempt);
        assertThatThrownBy(() -> payments.startPayment(order, BigDecimal.ONE, "INR", "first", deadline))
                .isInstanceOf(PaymentException.class);
        assertThatThrownBy(() -> payments.startPayment(order, amount, "INR", "first", deadline.plusSeconds(1)))
                .isInstanceOf(PaymentException.class);
        assertThat(payments.findByOrderId(UUID.randomUUID())).isEmpty();
        assertThat(state().terms().amount()).isEqualByComparingTo(amount);
        assertThat(state().terms().currency()).isEqualTo("INR");
        assertThat(state().terms().expiresAt()).isEqualTo(deadline.truncatedTo(java.time.temporal.ChronoUnit.MICROS));
        assertThat(state().attempts()).containsExactly(attempt);
    }

    @Test
    void concurrentStartsShareOnePaymentAndAttempt() throws Exception {
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return start("first");
            });
            var second = pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return start("first");
            });
            assertThat(first.get(20, TimeUnit.SECONDS)).isEqualTo(second.get(20, TimeUnit.SECONDS));
        }
        assertThat(state().attempts()).hasSize(1);
    }

    @Test
    void zeroTotalNeedsNoGatewayAndCannotBeCapturedOrRefunded() {
        var free = payments.startPayment(order, BigDecimal.ZERO, "INR", "free", deadline);
        assertThat(free.status()).isEqualTo(AttemptStatus.NO_PAYMENT_REQUIRED);
        assertThatThrownBy(() -> reconciliation.bind(order, free.attemptId(), provider, "ref"))
                .isInstanceOf(PaymentException.class);
        assertThatThrownBy(() -> payments.requestRefund(order, "refund")).isInstanceOf(PaymentException.class);
        assertThat(state().acceptedAttemptId()).isEmpty();
    }

    @Test
    void invalidMoneyAndElapsedDeadlineDoNotCreatePayment() {
        assertThatThrownBy(() -> payments.startPayment(order, amount, "INR", "key", Instant.now().minusSeconds(1)))
                .isInstanceOfSatisfying(PaymentException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(PaymentError.PAYMENT_EXPIRED));
        assertThatThrownBy(() -> payments.startPayment(order, new BigDecimal("1.001"), "INR", "key", deadline))
                .isInstanceOf(PaymentException.class);
        assertThatThrownBy(() -> payments.startPayment(order, amount, "USD", "key", deadline))
                .isInstanceOf(PaymentException.class);
        assertThat(payments.findByOrderId(order)).isEmpty();
    }

    @Test
    void unknownAttemptBlocksNewChargesUntilLookupResolvesIt() {
        var first = start("first");
        reconciliation.markUnknown(order, first.attemptId());
        assertThat(start("first").status()).isEqualTo(AttemptStatus.UNKNOWN);
        assertThatThrownBy(() -> start("second")).isInstanceOfSatisfying(PaymentException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(PaymentError.PAYMENT_UNRESOLVED));
        bind(first);
        reconciliation.apply(outcome(first, "lookup", PaymentOutcome.FAILED, null, null));
        assertThat(start("second").attemptId()).isNotEqualTo(first.attemptId());
        assertThat(state().attempts()).hasSize(2);
    }

    @Test
    void rejectsUnboundMismatchedOrReusedDelivery() {
        var first = start("first");
        var success = outcome(first, "one", PaymentOutcome.CAPTURED, "charge", null);
        assertThatThrownBy(() -> reconciliation.apply(success)).isInstanceOf(PaymentException.class);
        bind(first);
        assertThatThrownBy(() -> reconciliation.apply(successDelivery(first).amount(BigDecimal.ONE).build()))
                .isInstanceOf(PaymentException.class);
        assertThatThrownBy(() -> reconciliation.apply(successDelivery(first).currency("USD").build()))
                .isInstanceOf(PaymentException.class);
        assertThatThrownBy(() -> reconciliation.apply(successDelivery(first).providerReference("other").build()))
                .isInstanceOf(PaymentException.class);
        assertThatThrownBy(() -> reconciliation.apply(successDelivery(first).orderId(UUID.randomUUID()).build()))
                .isInstanceOf(PaymentException.class);
        assertThat(state().acceptedAttemptId()).isEmpty();
        reconciliation.apply(success);
        assertThatThrownBy(() -> reconciliation.apply(successDelivery(first).captureReference("different").build()))
                .isInstanceOf(PaymentException.class);
        assertThat(state().refunds()).isEmpty();
    }

    @Test
    void duplicateSuccessAndDelayedFailureLeaveOneCapture() {
        var first = start("first");
        bind(first);
        var success = outcome(first, "one", PaymentOutcome.CAPTURED, "charge", null);
        reconciliation.apply(success);
        reconciliation.apply(success);
        reconciliation.apply(successDelivery(first).eventId("two").build());
        reconciliation.apply(outcome(first, "three", PaymentOutcome.FAILED, null, null));
        assertThat(state().acceptedAttemptId()).contains(first.attemptId());
        assertThat(start("first").status()).isEqualTo(AttemptStatus.CAPTURED);
        assertThat(state().refunds()).isEmpty();
        assertThat(appliedCount()).isEqualTo(1L);
        assertThatThrownBy(() -> start("second")).isInstanceOf(PaymentException.class);
    }

    @Test
    void extraCaptureAfterRetryGetsSeparateFullRefund() {
        var first = start("first");
        bind(first);
        reconciliation.apply(outcome(first, "failed", PaymentOutcome.FAILED, null, null));
        var next = start("second");
        bind(next);
        reconciliation.apply(outcome(next, "won", PaymentOutcome.CAPTURED, "winner", null));
        reconciliation.apply(outcome(first, "late", PaymentOutcome.CAPTURED, "extra", null));
        reconciliation.apply(outcome(first, "again", PaymentOutcome.CAPTURED, "extra", null));
        assertThat(state().acceptedAttemptId()).contains(next.attemptId());
        assertThat(state().refunds()).hasSize(1);
        var reversal = state().refunds().getFirst();
        assertThat(reversal.reason()).isEqualTo(RefundReason.EXTRA_CAPTURE);
        assertThat(reversal.attemptId()).isEqualTo(first.attemptId());
        assertThat(reversal.completed()).isFalse();
        reconciliation.apply(outcome(first, "returned", PaymentOutcome.REFUNDED, "extra", "refund-extra"));
        assertThat(state().refunds().getFirst().completed()).isTrue();
        assertThat(payments.requestRefund(order, "cancel").refundId()).isNotEqualTo(reversal.refundId());
    }

    @Test
    void lateCaptureCreatesPendingReversalInsteadOfAcceptedPayment() {
        var first = start("first");
        bind(first);
        db.update("""
                UPDATE payment.payment SET expires_at = CURRENT_TIMESTAMP - INTERVAL '1 minute'
                WHERE order_id = :orderId
                """, Map.of("orderId", order));
        reconciliation.apply(outcome(first, "late", PaymentOutcome.CAPTURED, "charge", null));
        assertThat(state().acceptedAttemptId()).isEmpty();
        assertThat(state().refunds()).hasSize(1);
        assertThat(state().refunds().getFirst().reason()).isEqualTo(RefundReason.LATE_CAPTURE);
        assertThat(state().refunds().getFirst().completed()).isFalse();
    }

    @Test
    void fullRefundIsIdempotentAndRequiresVerifiedCompletion() {
        var first = start("first");
        bind(first);
        reconciliation.apply(outcome(first, "one", PaymentOutcome.CAPTURED, "charge", null));
        var result = outcome(first, "two", PaymentOutcome.REFUNDED, "charge", "refund");
        assertThatThrownBy(() -> reconciliation.apply(result)).isInstanceOf(PaymentException.class);
        var pending = payments.requestRefund(order, "cancel");
        assertThat(pending.completed()).isFalse();
        assertThat(payments.requestRefund(order, "cancel")).isEqualTo(pending);
        assertThatThrownBy(() -> payments.requestRefund(order, "other")).isInstanceOf(PaymentException.class);
        reconciliation.apply(result);
        reconciliation.apply(outcome(first, "three", PaymentOutcome.REFUNDED, "charge", "refund"));
        assertThat(payments.requestRefund(order, "cancel").completed()).isTrue();
        assertThat(state().refunds()).hasSize(1);
        assertThat(appliedCount()).isEqualTo(2L);
        assertThat(db.queryForObject("SELECT amount FROM payment.refund WHERE id = :id",
                Map.of("id", pending.refundId()), BigDecimal.class)).isEqualByComparingTo(amount);
    }

    private Long appliedCount() {
        return db.queryForObject("""
                SELECT count(*) FROM payment.payment_webhook WHERE provider = :provider AND applied
                """, Map.of("provider", provider), Long.class);
    }

    private PaymentApi.PaymentState state() {
        return payments.findByOrderId(order).orElseThrow();
    }

    private Attempt start(String key) {
        return payments.startPayment(order, amount, "INR", key, deadline);
    }

    private void bind(Attempt attempt) {
        reconciliation.bind(order, attempt.attemptId(), provider, attempt.attemptId().toString());
    }

    private VerifiedOutcome outcome(Attempt attempt, String event, PaymentOutcome outcome,
                                    String capture, String refund) {
        return delivery(attempt, event, outcome, capture, refund).build();
    }

    private VerifiedOutcome.VerifiedOutcomeBuilder successDelivery(Attempt attempt) {
        return delivery(attempt, "one", PaymentOutcome.CAPTURED, "charge", null);
    }

    private VerifiedOutcome.VerifiedOutcomeBuilder delivery(Attempt attempt, String event, PaymentOutcome outcome,
                                                             String capture, String refund) {
        return VerifiedOutcome.builder().orderId(order).attemptId(attempt.attemptId()).provider(provider)
                .providerReference(attempt.attemptId().toString()).eventId(event).outcome(outcome)
                .amount(amount).currency("INR").captureReference(capture).refundReference(refund);
    }
}
