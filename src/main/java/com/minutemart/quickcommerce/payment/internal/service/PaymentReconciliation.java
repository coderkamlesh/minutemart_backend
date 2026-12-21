package com.minutemart.quickcommerce.payment.internal.service;

import com.minutemart.quickcommerce.payment.api.PaymentApi.RefundReason;
import com.minutemart.quickcommerce.payment.events.PaymentAttemptFailed;
import com.minutemart.quickcommerce.payment.events.PaymentCaptured;
import com.minutemart.quickcommerce.payment.events.PaymentRefunded;
import com.minutemart.quickcommerce.payment.internal.dto.VerifiedOutcome;
import com.minutemart.quickcommerce.payment.internal.entity.Payment;
import com.minutemart.quickcommerce.payment.internal.entity.PaymentAttempt;
import com.minutemart.quickcommerce.payment.internal.entity.PaymentWebhook;
import com.minutemart.quickcommerce.payment.internal.enums.PaymentError;
import com.minutemart.quickcommerce.payment.internal.enums.PaymentOutcome;
import com.minutemart.quickcommerce.payment.internal.exception.PaymentException;
import com.minutemart.quickcommerce.payment.internal.repository.PaymentAttemptRepository;
import com.minutemart.quickcommerce.payment.internal.repository.PaymentRepository;
import com.minutemart.quickcommerce.payment.internal.repository.PaymentWebhookRepository;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PaymentReconciliation {
    private final PaymentRepository payments;
    private final PaymentAttemptRepository attempts;
    private final PaymentWebhookRepository deliveries;
    private final RefundService refunds;
    private final ApplicationEventPublisher events;

    void bind(UUID orderId, UUID attemptId, String provider, String reference) {
        if (provider == null || provider.isBlank() || provider.length() > 64
                || reference == null || reference.isBlank() || reference.length() > 200) {
            throw new PaymentException(PaymentError.PAYMENT_INVALID);
        }
        attempt(payment(orderId), attemptId).bind(provider, reference);
    }

    void markUnknown(UUID orderId, UUID attemptId) {
        attempt(payment(orderId), attemptId).markUnknown();
    }

    void apply(VerifiedOutcome input) {
        var payment = payment(input.orderId());
        var attempt = attempt(payment, input.attemptId());
        attempt.requireReference(input.provider(), input.providerReference());
        if (payment.getAmount().compareTo(input.amount()) != 0 || !payment.getCurrency().equals(input.currency())) {
            throw mismatch();
        }
        var replay = deliveries.findByProviderAndEventId(input.provider(), input.eventId());
        if (replay.isPresent()) {
            replay.get().requireSameDelivery(input);
            return;
        }
        switch (input.outcome()) {
            case FAILED -> failed(payment, attempt, input);
            case CAPTURED -> captured(payment, attempt, input);
            case REFUNDED -> refunded(payment, input);
        }
    }

    private void failed(Payment payment, PaymentAttempt attempt, VerifiedOutcome input) {
        boolean applied = attempt.fail();
        var delivery = save(payment, input, applied, false);
        if (applied) {
            events.publishEvent(new PaymentAttemptFailed(delivery.getId(), payment.getOrderId(),
                    payment.getId(), attempt.getId()));
        }
    }

    private void captured(Payment payment, PaymentAttempt attempt, VerifiedOutcome input) {
        var existing = deliveries.findByProviderAndCaptureReferenceAndOutcomeAndAppliedTrue(
                input.provider(), input.captureReference(), PaymentOutcome.CAPTURED);
        if (existing.isPresent()) {
            requireCaptureOwner(existing.get(), input);
            save(payment, input, false, false);
            return;
        }
        boolean extra = deliveries.findByPaymentIdAndPrimaryCaptureTrue(payment.getId()).isPresent();
        boolean accepted = !extra && !payment.expired();
        attempt.capture();
        var delivery = save(payment, input, true, accepted);
        if (!accepted) {
            refunds.reverse(payment, delivery, extra ? RefundReason.EXTRA_CAPTURE : RefundReason.LATE_CAPTURE);
        }
        events.publishEvent(new PaymentCaptured(delivery.getId(), payment.getOrderId(),
                payment.getId(), attempt.getId(), accepted));
    }

    private void refunded(Payment payment, VerifiedOutcome input) {
        var capture = deliveries.findByProviderAndCaptureReferenceAndOutcomeAndAppliedTrue(
                input.provider(), input.captureReference(), PaymentOutcome.CAPTURED).orElseThrow(this::mismatch);
        requireCaptureOwner(capture, input);
        var refund = refunds.forCapture(capture.getId());
        boolean applied = refund.complete(input.refundReference());
        var delivery = save(payment, input, applied, false);
        if (applied) {
            events.publishEvent(new PaymentRefunded(delivery.getId(), payment.getOrderId(),
                    payment.getId(), input.attemptId(), refund.getId()));
        }
    }

    private PaymentWebhook save(Payment payment, VerifiedOutcome input, boolean applied, boolean primary) {
        return deliveries.save(new PaymentWebhook(payment.getId(), input, applied, primary));
    }

    private void requireCaptureOwner(PaymentWebhook capture, VerifiedOutcome input) {
        if (!capture.getAttemptId().equals(input.attemptId())) {
            throw mismatch();
        }
    }

    private Payment payment(UUID orderId) {
        return payments.lockByOrderId(orderId).orElseThrow(this::mismatch);
    }

    private PaymentAttempt attempt(Payment payment, UUID attemptId) {
        return attempts.findByPaymentIdAndId(payment.getId(), attemptId).orElseThrow(this::mismatch);
    }

    private PaymentException mismatch() {
        return new PaymentException(PaymentError.PAYMENT_MISMATCH);
    }
}
