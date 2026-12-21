package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.repository.PutawayRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PutawayReconciler {
    private static final Logger log = LoggerFactory.getLogger(PutawayReconciler.class);
    private static final int PAGE_SIZE = 5;
    private int page;

    private final PutawayRepository putaways;
    private final PutawayHandover handover;

    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    public void reconcile() {
        var ids = putaways.unpublished(PageRequest.of(page, PAGE_SIZE));
        int failures = 0;
        for (var id : ids) {
            try {
                handover.reconcile(id);
            } catch (RuntimeException ex) {
                failures++;
                log.warn("Putaway handover failed for {}", id, ex);
            }
        }
        // Move past a full page of failures so one bad group cannot starve later putaways.
        if (ids.size() < PAGE_SIZE) {
            page = 0;
        } else if (failures == PAGE_SIZE) {
            page++;
        }
    }
}
