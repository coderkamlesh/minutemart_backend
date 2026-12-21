package com.minutemart.quickcommerce.order.internal.service;

import com.minutemart.quickcommerce.inventory.api.StockReservationApi.ReservationResult;
import com.minutemart.quickcommerce.order.events.OrderConfirmed;
import com.minutemart.quickcommerce.order.internal.dto.OrderWork;
import com.minutemart.quickcommerce.order.internal.entity.CustomerOrder;
import com.minutemart.quickcommerce.order.internal.enums.OrderError;
import com.minutemart.quickcommerce.order.internal.enums.PaymentDecision;
import com.minutemart.quickcommerce.order.internal.enums.RefundStatus;
import com.minutemart.quickcommerce.order.internal.exception.OrderException;
import com.minutemart.quickcommerce.order.internal.repository.CustomerOrderRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OrderLifecycleTransactions {
    private final CustomerOrderRepository orders;
    private final ApplicationEventPublisher events;

    void cancel(UUID customerId, UUID id) {
        var order = orders.lockById(id);
        if (order == null) {
            throw new OrderException(OrderError.ORDER_NOT_FOUND);
        }
        order.cancel(customerId, Instant.now());
    }

    Optional<OrderWork> claim(UUID id) {
        var order = orders.lockById(id);
        if (order == null || !order.claimWorkflow(Instant.now())) {
            return Optional.empty();
        }
        return Optional.of(order.work());
    }

    Optional<OrderWork> decide(OrderWork work, PaymentDecision decision) {
        return current(work).map(order -> {
            order.decide(decision, Instant.now());
            return order.work();
        });
    }

    Optional<OrderWork> settle(OrderWork work, ReservationResult result) {
        return current(work).map(order -> {
            if (order.settle(result, Instant.now())) {
                events.publishEvent(new OrderConfirmed(order.getId(), work.customerId(),
                        order.getStoreId(), result.id()));
            }
            return order.work();
        });
    }

    void finish(OrderWork work, RefundStatus refunds) {
        current(work).ifPresent(order -> order.finishWorkflow(refunds, Instant.now()));
    }

    private Optional<CustomerOrder> current(OrderWork work) {
        return Optional.ofNullable(orders.lockById(work.orderId()))
                .filter(order -> order.ownsClaim(work.claimId()));
    }
}
