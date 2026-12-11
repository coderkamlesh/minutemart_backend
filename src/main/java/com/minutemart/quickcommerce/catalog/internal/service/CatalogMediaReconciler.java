package com.minutemart.quickcommerce.catalog.internal.service;

import com.minutemart.quickcommerce.catalog.internal.entity.MediaAttachment;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaAttachmentState;
import com.minutemart.quickcommerce.storage.api.StorageApi;
import com.minutemart.quickcommerce.storage.api.StorageObjectStatus;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Repairs interrupted attachment publication and retries durable unlink intents. */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class CatalogMediaReconciler {
    private static final Logger log = LoggerFactory.getLogger(CatalogMediaReconciler.class);
    private final CatalogMediaTransactions transactions;
    private final StorageApi storage;

    @Scheduled(fixedDelayString = "${storage.cleanup-delay}")
    public void reconcile() {
        for (var attachment : transactions.due()) {
            try {
                reconcile(attachment);
            } catch (RuntimeException ex) {
                log.warn("Catalog media reconciliation failed for {}", attachment.getId(), ex);
                transactions.reschedule(attachment.getId(), Instant.now().plus(Duration.ofMinutes(5)), false);
            }
        }
    }

    private void reconcile(MediaAttachment attachment) {
        var reference = CatalogMediaTransactions.reference(attachment);
        if (attachment.getState() == MediaAttachmentState.STAGED) {
            storage.expirePending(reference);
            var object = storage.find(reference);
            if (object.isPresent() && object.get().status() == StorageObjectStatus.READY) {
                transactions.publish(attachment.getId());
                return;
            }
            if (object.isEmpty() || object.get().status() == StorageObjectStatus.DELETED
                    || object.get().status() == StorageObjectStatus.DELETE_PENDING) {
                if (!transactions.retireStaged(attachment.getId())) { return; }
            } else {
                transactions.reschedule(attachment.getId(), Instant.now().plus(Duration.ofMinutes(5)), false);
                return;
            }
        }
        boolean deleted = storage.find(reference).isEmpty() || storage.requestDelete(reference);
        transactions.reschedule(attachment.getId(), Instant.now().plus(Duration.ofMinutes(5)), deleted);
    }
}
