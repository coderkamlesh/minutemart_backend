package com.minutemart.quickcommerce.fulfillment.internal.listener;

import com.minutemart.quickcommerce.fulfillment.internal.service.PickTaskIntake;
import com.minutemart.quickcommerce.order.events.OrderConfirmed;
import java.time.Duration;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OrderConfirmedListener {
    private final PickTaskIntake intake;
    private final IncompleteEventPublications publications;

    @ApplicationModuleListener
    public void confirmed(OrderConfirmed event) {
        intake.receive(event);
    }

    @Scheduled(fixedDelay = 300_000, initialDelay = 300_000)
    public void recover() {
        publications.resubmitIncompletePublications(ResubmissionOptions.defaults()
                .withMinAge(Duration.ofMinutes(5))
                .withFilter(publication -> publication.getEvent() instanceof OrderConfirmed));
    }
}
