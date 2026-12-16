package com.minutemart.quickcommerce.delivery.internal.service;

import com.minutemart.quickcommerce.fulfillment.api.ReadyPackageApi;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PackageBackfill implements CommandLineRunner {
    private final ReadyPackageApi packages;
    private final PackageIntake intake;

    @Override
    public void run(String... args) {
        UUID cursor = null;
        while (true) {
            var page = packages.readyAfter(cursor);
            if (page.isEmpty()) {
                return;
            }
            page.forEach(item -> intake.receive(item.packageId()));
            cursor = page.getLast().packageId();
        }
    }
}
