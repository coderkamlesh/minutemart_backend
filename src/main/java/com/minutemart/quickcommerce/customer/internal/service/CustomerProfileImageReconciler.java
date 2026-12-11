package com.minutemart.quickcommerce.customer.internal.service;

import com.minutemart.quickcommerce.customer.internal.entity.ProfileImageAttachment;
import com.minutemart.quickcommerce.customer.internal.enums.ProfileImageState;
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

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class CustomerProfileImageReconciler {
    private static final Logger log = LoggerFactory.getLogger(CustomerProfileImageReconciler.class);
    private final CustomerProfileImageTransactions transactions;
    private final StorageApi storage;

    @Scheduled(fixedDelayString = "${storage.cleanup-delay}")
    public void reconcile() {
        for (var attachment : transactions.due()) {
            try {
                reconcile(attachment);
            } catch (RuntimeException ex) {
                log.warn("Profile image reconciliation failed for {}", attachment.getId(), ex);
                transactions.reschedule(attachment.getId(), Instant.now().plus(Duration.ofMinutes(5)), false);
            }
        }
    }

    private void reconcile(ProfileImageAttachment attachment) {
        var reference = CustomerProfileImageTransactions.reference(attachment);
        if (attachment.getState() == ProfileImageState.STAGED) {
            boolean cancelled = transactions.retireIfInactive(attachment.getId());
            if (!cancelled) { storage.expirePending(reference); }
            var object = storage.find(reference);
            if (!cancelled && object.isPresent() && object.get().status() == StorageObjectStatus.READY) {
                transactions.publish(attachment.getId());
                return;
            }
            if (cancelled || object.isEmpty() || object.get().status() == StorageObjectStatus.DELETED
                    || object.get().status() == StorageObjectStatus.DELETE_PENDING) {
                if (!cancelled && !transactions.retireStaged(attachment.getId())) { return; }
            } else {
                transactions.reschedule(attachment.getId(), Instant.now().plus(Duration.ofMinutes(5)), false);
                return;
            }
        }
        boolean deleted = storage.find(reference).isEmpty() || storage.requestDelete(reference);
        transactions.reschedule(attachment.getId(), Instant.now().plus(Duration.ofMinutes(5)), deleted);
    }
}
