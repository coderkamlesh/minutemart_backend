package com.minutemart.quickcommerce.inventory.internal.service;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StockExpiryReconciler {
    private static final int BATCH_SIZE = 250;
    private static final int MAX_BATCHES = 10;
    private final StockExpiryService expiry;

    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    public void reconcile() {
        // Commit each batch separately; locked or newly released packs are revisited on later runs.
        for (int batch = 0; batch < MAX_BATCHES; batch++) {
            if (expiry.blockExpired(BATCH_SIZE) < BATCH_SIZE) {
                break;
            }
        }
    }
}
