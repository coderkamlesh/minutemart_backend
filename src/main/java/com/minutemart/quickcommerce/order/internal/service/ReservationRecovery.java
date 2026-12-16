package com.minutemart.quickcommerce.order.internal.service;

import com.minutemart.quickcommerce.inventory.api.StockReservationApi;
import com.minutemart.quickcommerce.order.internal.enums.OrderStatus;
import com.minutemart.quickcommerce.order.internal.repository.CustomerOrderRepository;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ReservationRecovery {
    private final OrderTransactions transactions;
    private final OrderLifecycle lifecycle;
    private final CustomerOrderRepository orders;
    private final StockReservationApi inventory;

    void reconcile(UUID id) {
        transactions.claim(id).ifPresent(attempt -> {
            try {
                var existing = inventory.getByOrderId(id);
                if (existing.isPresent()) {
                    transactions.record(id, existing.get());
                } else if (!attempt.mayReserve()) {
                    transactions.reject(id);
                } else {
                    reserve(attempt.command());
                }
            } catch (RuntimeException uncertain) {
                log.warn("Reservation pending for order {}: {}", id, uncertain.getClass().getSimpleName());
            }
        });
    }

    private void reserve(StockReservationApi.ReserveStockCommand command) {
        StockReservationApi.ReservationResult result;
        try {
            result = inventory.reserve(command);
        } catch (BusinessException failure) {
            if (!"STOCK_UNAVAILABLE".equals(failure.getCode().name())) {
                throw failure;
            }
            transactions.reject(command.orderId());
            return;
        }
        transactions.record(command.orderId(), result);
    }

    @Scheduled(fixedDelay = 15000)
    void recover() {
        var now = Instant.now();
        orders.findTop50ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAt(OrderStatus.RESERVING, now)
                .forEach(order -> reconcile(order.getId()));
        orders.findTop50ByReconcileAtLessThanEqualOrderByReconcileAt(now)
                .forEach(order -> lifecycle.reconcile(order.getId()));
    }
}
