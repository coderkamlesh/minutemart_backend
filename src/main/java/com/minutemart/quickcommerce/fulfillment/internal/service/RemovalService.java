package com.minutemart.quickcommerce.fulfillment.internal.service;

import com.minutemart.quickcommerce.fulfillment.internal.dto.RemovalResponse;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickError;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickStatus;
import com.minutemart.quickcommerce.fulfillment.internal.exception.PickException;
import com.minutemart.quickcommerce.inventory.api.OrderConsumptionApi.Result;
import com.minutemart.quickcommerce.inventory.api.OrderConsumptionApi;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class RemovalService {
    private final RemovalTransactions transactions;
    private final PickTransactions picks;
    private final OrderConsumptionApi inventory;

    public RemovalResponse remove(UUID store, UUID task, UUID actor, Set<String> roles, UUID operationId) {
        var status = transactions.start(store, task, actor, roles, operationId);
        if (status == PickStatus.POSTING) {
            reconcile(task);
            status = picks.current(store, task, actor, roles).status();
        }
        if (status == PickStatus.REVIEW_REQUIRED) {
            throw new PickException(PickError.PICK_REVIEW_REQUIRED);
        }
        return new RemovalResponse(task, status);
    }

    void reconcile(UUID task) {
        try {
            transactions.begin(task).ifPresent(removal -> {
                Result outcome;
                try {
                    outcome = inventory.consume(removal);
                } catch (BusinessException rejected) {
                    // Inventory rolled back the entire posting, including any capacity changes.
                    outcome = Result.REJECTED;
                }
                transactions.finish(removal, outcome);
            });
        } catch (RuntimeException uncertain) {
            log.warn("Removal pending for task {}: {}", task, uncertain.getClass().getSimpleName());
        }
    }
}
