package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.enums.AllocationStatus;
import com.minutemart.quickcommerce.inventory.internal.repository.TransferExpiryQueries;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class TransferExpiryReconciler {
    private static final Logger log = LoggerFactory.getLogger(TransferExpiryReconciler.class);
    private final TransferExpiryQueries transferExpiryQueries;
    private final TransferExpiry expiry;
    private int page;

    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    public void reconcile() {
        var ids = transferExpiryQueries.expiredReservations(AllocationStatus.RESERVED, InventoryDates.today(), PageRequest.of(page, 25));
        int failures = 0;
        for (var id : ids) {
            try {
                expiry.release(id);
            } catch (RuntimeException ex) {
                failures++;
                log.warn("Transfer expiry failed for {}", id, ex);
            }
        }
        page = failures == 25 ? page + 1 : 0;
    }
}
