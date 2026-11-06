package com.minutemart.quickcommerce.identity.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Defers external delivery side effects until the surrounding transaction has committed.
 *
 * <p>This closes the window where a raw OTP or invitation token is delivered but the owning
 * database state is rolled back. Delivery failures after commit are logged, not surfaced to the
 * caller, because the business transaction has already succeeded. Durable retry requires the
 * outbox workflow documented in ADR-0004 and ADR-0005.</p>
 */
@Component
public class AfterCommitActions {

    private static final Logger log = LoggerFactory.getLogger(AfterCommitActions.class);

    public void execute(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    run(action);
                }
            });
            return;
        }
        run(action);
    }

    private static void run(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException exception) {
            log.error("Identity delivery action failed after commit", exception);
        }
    }
}
