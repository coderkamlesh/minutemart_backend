package com.minutemart.quickcommerce.fulfillment.internal.service;

import com.minutemart.quickcommerce.fulfillment.internal.dto.PickTaskView;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickError;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickStatus;
import com.minutemart.quickcommerce.fulfillment.internal.exception.PickException;
import com.minutemart.quickcommerce.order.api.OrderPickApi;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class PickTaskService {
    private final PickTransactions transactions;
    private final OrderPickApi orders;

    public List<PickTaskView> list(UUID store, UUID actor, Set<String> roles, int page) {
        return transactions.list(store, actor, roles, page);
    }

    public PickTaskView claim(UUID store, UUID task, UUID actor, Set<String> roles) {
        var view = transactions.assign(store, task, actor, roles);
        if (view.status() == PickStatus.CLAIMING) {
            reconcile(task);
            view = transactions.current(store, task, actor, roles);
        }
        if (view.status() == PickStatus.REVIEW_REQUIRED) {
            throw new PickException(PickError.PICK_TASK_CONFLICT);
        }
        return view;
    }

    void reconcile(UUID task) {
        transactions.begin(task).ifPresent(request -> {
            try {
                var result = orders.claimPick(request.orderId(), request.storeId(), request.reservationId(),
                        request.taskId(), request.accountId());
                transactions.finish(request, result);
            } catch (RuntimeException uncertain) {
                log.warn("Pick claim pending for task {}: {}", task, uncertain.getClass().getSimpleName());
            }
        });
    }
}
