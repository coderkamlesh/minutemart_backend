package com.minutemart.quickcommerce.fulfillment.internal.service;

import com.minutemart.quickcommerce.fulfillment.internal.entity.PickTask;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickError;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickStatus;
import com.minutemart.quickcommerce.fulfillment.internal.exception.PickException;
import com.minutemart.quickcommerce.fulfillment.internal.repository.PickProgressQuery;
import com.minutemart.quickcommerce.fulfillment.internal.repository.PickTaskRepository;
import com.minutemart.quickcommerce.inventory.api.OrderConsumptionApi.Removal;
import com.minutemart.quickcommerce.inventory.api.OrderConsumptionApi.Result;
import com.minutemart.quickcommerce.store.api.StoreStockApi;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class RemovalTransactions {
    private final StoreStockApi stores;
    private final PickTaskRepository tasks;
    private final PickProgressQuery progress;

    PickStatus start(UUID store, UUID taskId, UUID actor, Set<String> roles, UUID operation) {
        stores.requireKeeper(store, actor, roles);
        var role = roles.stream().filter("STORE_STAFF"::equals).findFirst()
                .orElseThrow(() -> new PickException(PickError.PICK_NOT_ASSIGNED));
        PickTask task = tasks.findByIdAndStoreId(taskId, store)
                .orElseThrow(() -> new PickException(PickError.PICK_TASK_NOT_FOUND));
        task.requirePicker(actor);
        var now = Instant.now();
        task.startRemoval(operation, role, now);
        return task.view(now).status();
    }

    Optional<Removal> begin(UUID id) {
        return tasks.lockById(id).flatMap(task -> task.removalDue(Instant.now(), progress.counts(id)));
    }

    void finish(Removal removal, Result result) {
        tasks.lockById(removal.taskId()).orElseThrow()
                .finishRemoval(removal.operationId(), result, Instant.now());
    }
}
