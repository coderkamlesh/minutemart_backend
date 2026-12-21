package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.entity.AgreementPdfWork;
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
class AgreementPdfReconciler {
    private static final Logger log = LoggerFactory.getLogger(AgreementPdfReconciler.class);
    private final AgreementPdfTransactions transactions;
    private final StorageApi storage;

    @Scheduled(fixedDelayString = "${storage.cleanup-delay}")
    public void reconcile() {
        for (var work : transactions.due()) {
            try {
                reconcile(work);
            } catch (RuntimeException ex) {
                log.warn("Agreement PDF reconciliation failed for {}", work.getStorageObjectId(), ex);
                transactions.complete(work, false);
            }
        }
    }

    private void reconcile(AgreementPdfWork work) {
        var reference = AgreementPdfTransactions.reference(work.getAgreementId(), work.getStorageObjectId());
        var status = storage.find(reference).map(file -> file.status()).orElse(StorageObjectStatus.DELETED);
        if (!work.isStaging()) {
            transactions.complete(work, status == StorageObjectStatus.DELETED || storage.delete(reference));
        } else if (status == StorageObjectStatus.READY) {
            transactions.publish(work.getAgreementId(), work.getStorageObjectId());
        } else {
            transactions.complete(work, status != StorageObjectStatus.PENDING);
        }
    }
}
