package com.minutemart.quickcommerce.order.internal.listener;

import com.minutemart.quickcommerce.order.internal.repository.CustomerOrderRepository;
import com.minutemart.quickcommerce.payment.events.PaymentCaptured;
import com.minutemart.quickcommerce.payment.events.PaymentRefunded;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PaymentOutcomeListener {
    private final CustomerOrderRepository orders;
    private final IncompleteEventPublications publications;

    @ApplicationModuleListener
    public void captured(PaymentCaptured event) {
        wake(event.orderId());
    }

    @ApplicationModuleListener
    public void refunded(PaymentRefunded event) {
        wake(event.orderId());
    }

    private void wake(UUID id) {
        var order = orders.lockById(id);
        if (order != null) {
            order.wake(Instant.now());
        }
    }

    @Scheduled(fixedDelay = 300_000, initialDelay = 300_000)
    public void retry() {
        publications.resubmitIncompletePublications(ResubmissionOptions.defaults()
                .withMinAge(Duration.ofMinutes(5))
                .withFilter(publication -> publication.getEvent() instanceof PaymentCaptured
                        || publication.getEvent() instanceof PaymentRefunded));
    }
}
