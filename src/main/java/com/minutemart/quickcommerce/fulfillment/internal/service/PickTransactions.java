package com.minutemart.quickcommerce.fulfillment.internal.service;

import com.minutemart.quickcommerce.fulfillment.internal.dto.PickClaim;
import com.minutemart.quickcommerce.fulfillment.internal.dto.PickTaskView;
import com.minutemart.quickcommerce.fulfillment.internal.entity.PickTask;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickError;
import com.minutemart.quickcommerce.fulfillment.internal.exception.PickException;
import com.minutemart.quickcommerce.fulfillment.internal.repository.PickTaskRepository;
import com.minutemart.quickcommerce.order.api.OrderPickApi.ClaimResult;
import com.minutemart.quickcommerce.store.api.StoreStockApi;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PickTransactions {
    private static final int PAGE_SIZE = 50;
    private final PickTaskRepository tasks;
    private final StoreStockApi stores;

    List<PickTaskView> list(UUID store, UUID actor, Set<String> roles, int page) {
        stores.requireKeeper(store, actor, roles);
        if (page < 0 || page > Integer.MAX_VALUE / PAGE_SIZE) {
            throw new PickException(PickError.PICK_PAGE_INVALID);
        }
        var now = Instant.now();
        return tasks.findByStoreIdOrderByDeadlineDescIdAsc(store, PageRequest.of(page, PAGE_SIZE))
                .stream().map(task -> task.view(now)).toList();
    }

    PickTaskView assign(UUID store, UUID id, UUID actor, Set<String> roles) {
        stores.requireKeeper(store, actor, roles);
        var task = tasks.findByIdAndStoreId(id, store)
                .orElseThrow(() -> new PickException(PickError.PICK_TASK_NOT_FOUND));
        var now = Instant.now();
        task.assign(actor, now);
        return task.view(now);
    }

    PickTaskView current(UUID store, UUID id, UUID actor, Set<String> roles) {
        stores.requireKeeper(store, actor, roles);
        return tasks.findByIdAndStoreId(id, store)
                .orElseThrow(() -> new PickException(PickError.PICK_TASK_NOT_FOUND))
                .view(Instant.now());
    }

    Optional<PickClaim> begin(UUID id) {
        return tasks.lockById(id).filter(task -> task.retryDue(Instant.now())).map(PickTask::claim);
    }

    void finish(PickClaim request, ClaimResult result) {
        tasks.lockById(request.taskId()).ifPresent(task -> task.resolve(request, result, Instant.now()));
    }

    void expire(UUID id) {
        tasks.lockById(id).ifPresent(task -> task.checkDeadline(Instant.now()));
    }
}
