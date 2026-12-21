package com.minutemart.quickcommerce.notification.internal.listener;

import com.minutemart.quickcommerce.fulfillment.events.PackageReady;
import com.minutemart.quickcommerce.order.events.OrderConfirmed;
import java.time.Duration;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class NotificationRecovery {
    private final IncompleteEventPublications publications;

    @Scheduled(fixedDelay = 300_000, initialDelay = 300_000)
    public void retry() {
        publications.resubmitIncompletePublications(ResubmissionOptions.defaults()
                .withMinAge(Duration.ofMinutes(5))
                .withFilter(publication -> publication.getEvent() instanceof OrderConfirmed
                        || publication.getEvent() instanceof PackageReady));
    }
}
