package com.minutemart.quickcommerce.fulfillment.internal.service;

import com.minutemart.quickcommerce.fulfillment.internal.enums.PickStatus;
import com.minutemart.quickcommerce.fulfillment.internal.repository.PickTaskRepository;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PickRecovery {
    private final PickTaskIntake intake;
    private final PickTaskService service;
    private final PickTaskRepository tasks;
    private final PickTransactions transactions;
    private final RemovalService removals;
    private UUID cursor;

    @Scheduled(fixedDelay = 15_000)
    void recover() {
        var now = Instant.now();
        tasks.findTop100ByStatusInAndDeadlineLessThanEqualOrderByDeadline(
                Set.of(PickStatus.READY, PickStatus.CLAIMING, PickStatus.CLAIMED, PickStatus.SCANNED), now)
                .forEach(task -> transactions.expire(task.getId()));
        tasks.findTop50ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAt(PickStatus.CLAIMING, now)
                .forEach(task -> service.reconcile(task.getId()));
        tasks.findTop50ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAt(PickStatus.POSTING, now)
                .forEach(task -> removals.reconcile(task.getId()));
    }

    @Scheduled(fixedDelay = 30_000)
    void backfill() {
        cursor = intake.backfill(cursor);
    }
}
