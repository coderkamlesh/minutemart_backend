package com.minutemart.quickcommerce.order.internal.service;

import com.minutemart.quickcommerce.cart.api.CartApi;
import com.minutemart.quickcommerce.inventory.api.StockReservationApi.ConfirmReservationCommand;
import com.minutemart.quickcommerce.inventory.api.StockReservationApi.ReleaseReservationCommand;
import com.minutemart.quickcommerce.inventory.api.StockReservationApi.Status;
import com.minutemart.quickcommerce.inventory.api.StockReservationApi;
import com.minutemart.quickcommerce.order.internal.dto.OrderWork;
import com.minutemart.quickcommerce.order.internal.enums.OrderStatus;
import java.util.Optional;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OrderLifecycle {
    private final OrderLifecycleTransactions transactions;
    private final OrderPayments payments;
    private final StockReservationApi inventory;
    private final CartApi carts;

    void reconcile(UUID id) {
        try {
            transactions.claim(id).ifPresent(this::reconcileClaimed);
        } catch (RuntimeException failure) {
            log.warn("Order reconciliation pending for {}: {}", id, failure.getClass().getSimpleName());
        }
    }

    void reconcileClaimed(OrderWork work) {
        transactions.decide(work, payments.decision(work))
                .flatMap(this::resolveHold)
                .ifPresent(this::finish);
    }

    private Optional<OrderWork> resolveHold(OrderWork work) {
        if (work.status() == OrderStatus.CONFIRMED || work.status() == OrderStatus.CANCELLED
                || work.status() == OrderStatus.RETURNED) {
            return Optional.of(work);
        }
        var hold = inventory.getByOrderId(work.orderId())
                .filter(row -> work.reservationId().equals(row.id()) && work.storeId().equals(row.storeId())
                        && work.orderId().equals(row.orderId()))
                .orElseThrow(() -> new IllegalStateException("Missing matching reservation"));
        if (hold.status() == Status.ACTIVE) {
            switch (work.status()) {
                case AWAITING_PAYMENT -> {
                    return Optional.of(work);
                }
                case CONFIRMING -> hold = inventory.confirm(
                        new ConfirmReservationCommand(work.orderId(), work.reservationId()));
                case CANCELLING, EXPIRED -> hold = inventory.release(new ReleaseReservationCommand(
                        work.orderId(), work.reservationId(), work.status().name()));
                default -> throw new IllegalStateException("Unexpected active reservation");
            }
        }
        if (work.status() == OrderStatus.EXPIRED) {
            if (hold.status() != Status.EXPIRED && hold.status() != Status.RELEASED) {
                throw new IllegalStateException("Expired order still holds stock");
            }
            return Optional.of(work);
        }
        return transactions.settle(work, hold);
    }

    private void finish(OrderWork work) {
        if (work.cartPending()) {
            carts.completePurchasedCart(work.customerId(), work.cartId(), work.revision());
        }
        transactions.finish(work, payments.reconcileRefunds(work));
    }
}
