package com.minutemart.quickcommerce.store.internal.service;

import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ReplenishmentBackfill {
    private static final Logger log = LoggerFactory.getLogger(ReplenishmentBackfill.class);
    private final ReplenishmentReplay approvals;
    private UUID cursor;
    private boolean retry;
    private boolean finished;

    // One bounded scan per startup. A failed publication never prevents later IDs from being visited.
    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    public void scan() {
        if (finished) {
            return;
        }
        var ids = approvals.approvedIdsAfter(cursor);
        if (ids.isEmpty()) {
            finished = !retry;
            retry = false;
            cursor = null;
            return;
        }
        for (var id : ids) {
            try {
                approvals.replay(id);
            } catch (RuntimeException ex) {
                retry = true;
                log.warn("Replenishment backfill failed for {}", id, ex);
            }
            cursor = id;
        }
    }
}
