package com.minutemart.quickcommerce.delivery.internal.listener;

import com.minutemart.quickcommerce.delivery.internal.service.PackageIntake;
import com.minutemart.quickcommerce.fulfillment.events.PackageReady;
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
class PackageReadyListener {
    private final PackageIntake intake;
    private final IncompleteEventPublications publications;

    @ApplicationModuleListener
    public void ready(PackageReady event) {
        intake.receive(event.packageId());
    }

    @Scheduled(fixedDelay = 300_000, initialDelay = 300_000)
    public void recover() {
        publications.resubmitIncompletePublications(ResubmissionOptions.defaults()
                .withMinAge(Duration.ofMinutes(5))
                .withFilter(publication -> publication.getEvent() instanceof PackageReady));
    }
}
