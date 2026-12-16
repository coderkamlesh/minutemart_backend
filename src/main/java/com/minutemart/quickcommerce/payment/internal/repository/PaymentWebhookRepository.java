package com.minutemart.quickcommerce.payment.internal.repository;

import com.minutemart.quickcommerce.payment.internal.entity.PaymentWebhook;
import com.minutemart.quickcommerce.payment.internal.enums.PaymentOutcome;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentWebhookRepository extends JpaRepository<PaymentWebhook, UUID> {
    Optional<PaymentWebhook> findByProviderAndEventId(String provider, String eventId);
    Optional<PaymentWebhook> findByPaymentIdAndPrimaryCaptureTrue(UUID paymentId);
    Optional<PaymentWebhook> findByProviderAndCaptureReferenceAndOutcomeAndAppliedTrue(
            String provider, String captureReference, PaymentOutcome outcome);
}
