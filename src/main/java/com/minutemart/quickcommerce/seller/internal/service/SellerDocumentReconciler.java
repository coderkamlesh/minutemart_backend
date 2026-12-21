package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.enums.DocumentState;
import com.minutemart.quickcommerce.storage.api.StorageApi;
import com.minutemart.quickcommerce.storage.api.StorageObjectStatus;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SellerDocumentReconciler {
    private static final Logger log = LoggerFactory.getLogger(SellerDocumentReconciler.class);
    private final SellerDocumentTransactions transactions;
    private final StorageApi storage;

    @Scheduled(fixedDelayString = "${storage.cleanup-delay}")
    public void reconcile() {
        for (var work : transactions.due()) {
            try {
                reconcile(work);
            } catch (RuntimeException ex) {
                log.warn("Seller document reconciliation failed for {}", work.id(), ex);
                transactions.complete(work, false);
            }
        }
    }

    private void reconcile(SellerDocumentTransactions.Work work) {
        var reference = work.reference();
        var status = storage.find(reference).map(snapshot -> snapshot.status()).orElse(StorageObjectStatus.DELETED);
        if (work.state() == DocumentState.DELETE_PENDING) {
            transactions.complete(work, status == StorageObjectStatus.DELETED || storage.delete(reference));
        } else if (status == StorageObjectStatus.READY) {
            transactions.publish(reference.ownerId(), work.id());
        } else {
            transactions.complete(work, status != StorageObjectStatus.PENDING);
        }
    }
}
