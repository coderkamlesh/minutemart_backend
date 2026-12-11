package com.minutemart.quickcommerce.storage.internal.service;

import com.minutemart.quickcommerce.storage.internal.adapter.ObjectStorageAdapter;
import com.minutemart.quickcommerce.storage.internal.exception.StorageException;
import com.minutemart.quickcommerce.storage.internal.config.StorageProperties;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deletes expired PENDING uploads, retries DELETE_PENDING objects and deletes
 * blobs of superseded write attempts. Expired rows are claimed atomically
 * (PENDING to DELETE_PENDING under a row lock) before any remote delete, so a
 * concurrently finishing upload either wins READY first or loses its fenced
 * write and compensates its own blob. Deletion is idempotent: a missing
 * remote object counts as deleted.
 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class StorageCleanupService {

    private static final Logger log = LoggerFactory.getLogger(StorageCleanupService.class);
    private static final int BATCH_SIZE = 50;

    private final StorageObjectTransactionService transactions;
    private final ObjectStorageAdapter adapter;
    private final StorageProperties properties;

    @Scheduled(fixedDelayString = "${storage.cleanup-delay:PT5M}")
    public void cleanupExpiredObjects() {
        cleanupOnce();
    }

    public void cleanupOnce() {
        deleteRetiredAttempts();

        List<UUID> expiredIds = transactions.findExpiredPendingIds(Instant.now(), BATCH_SIZE);
        for (UUID objectId : expiredIds) {
            transactions.claimExpiredPending(objectId, Instant.now())
                    .ifPresent(this::deleteAndMarkDeleted);
        }

        List<StorageObjectTransactionService.StoredObjectRef> deletePending =
                transactions.findDeletePending(BATCH_SIZE);
        deletePending.forEach(this::deleteAndMarkDeleted);
    }

    private void deleteRetiredAttempts() {
        for (var retired : transactions.findPendingRetiredAttempts(BATCH_SIZE)) {
            try {
                adapter.delete(retired.bucket(), retired.objectKey());
            } catch (StorageException ex) {
                log.warn("Retired attempt delete failed for attempt {}; will retry later",
                        retired.id(), ex);
                transactions.rescheduleRetiredAttempt(retired.id(), Instant.now(), properties.cleanupDelay(), false);
                continue;
            }
            transactions.rescheduleRetiredAttempt(retired.id(), Instant.now(), properties.cleanupDelay(), true);
        }
    }

    private void deleteAndMarkDeleted(StorageObjectTransactionService.StoredObjectRef reference) {
        try {
            adapter.delete(reference.bucket(), reference.objectKey());
        } catch (StorageException ex) {
            log.warn("Cleanup delete failed for stored object {}; will retry later",
                    reference.id(), ex);
            transactions.rescheduleDeletePending(reference.id(), Instant.now());
            return;
        }
        transactions.markDeleted(reference.id(), Instant.now());
    }
}
