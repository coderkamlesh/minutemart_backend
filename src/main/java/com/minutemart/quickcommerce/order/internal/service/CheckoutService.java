package com.minutemart.quickcommerce.order.internal.service;

import com.minutemart.quickcommerce.cart.api.CartApi;
import com.minutemart.quickcommerce.cart.api.CartCheckout;
import com.minutemart.quickcommerce.customer.api.CustomerIdentityApi;
import com.minutemart.quickcommerce.order.internal.dto.CheckoutRequest;
import com.minutemart.quickcommerce.order.internal.dto.OrderHistory;
import com.minutemart.quickcommerce.order.internal.dto.OrderResponse;
import com.minutemart.quickcommerce.order.internal.dto.OrderWork;
import com.minutemart.quickcommerce.order.internal.enums.OrderError;
import com.minutemart.quickcommerce.order.internal.exception.OrderException;
import com.minutemart.quickcommerce.order.internal.repository.CustomerOrderRepository;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CheckoutService {
    private final CustomerIdentityApi identities;
    private final CartApi carts;
    private final CustomerOrderRepository orders;
    private final OrderTransactions transactions;
    private final ReservationRecovery recovery;
    private final OrderLifecycle lifecycle;
    private final OrderLifecycleTransactions lifecycleTransactions;

    public OrderResponse checkout(UUID accountId, CheckoutRequest request) {
        UUID customerId = customer(accountId);
        UUID id = replay(customerId, request).orElseGet(() -> create(customerId, request));
        recovery.reconcile(id);
        lifecycle.reconcile(id);
        return ownedOrder(customerId, id);
    }

    OrderWork paymentOrder(UUID accountId, UUID orderId) {
        return orders.findByIdAndCustomerId(orderId, customer(accountId))
                .orElseThrow(() -> new OrderException(OrderError.ORDER_NOT_FOUND)).work();
    }

    public OrderResponse get(UUID accountId, UUID id) {
        return ownedOrder(customer(accountId), id);
    }

    public OrderResponse cancel(UUID accountId, UUID id) {
        UUID customerId = customer(accountId);
        lifecycleTransactions.cancel(customerId, id);
        lifecycle.reconcile(id);
        return ownedOrder(customerId, id);
    }

    public OrderHistory history(UUID accountId, UUID id) {
        return orders.findByIdAndCustomerId(id, customer(accountId))
                .orElseThrow(() -> new OrderException(OrderError.ORDER_NOT_FOUND))
                .history(Instant.now());
    }

    private UUID create(UUID customerId, CheckoutRequest request) {
        if (alreadySubmitted(customerId, request)) {
            return replay(customerId, request).orElseThrow(() -> new OrderException(OrderError.CART_ALREADY_ORDERED));
        }
        try {
            return transactions.create(customerId, request, evaluate(customerId));
        } catch (DataIntegrityViolationException | OrderException conflict) {
            // The winner may have committed and changed availability during quote evaluation.
            var winner = replay(customerId, request);
            if (winner.isPresent()) {
                return winner.get();
            }
            if (alreadySubmitted(customerId, request)) {
                throw new OrderException(OrderError.CART_ALREADY_ORDERED);
            }
            throw conflict;
        }
    }

    private boolean alreadySubmitted(UUID customerId, CheckoutRequest request) {
        return orders.existsByCustomerIdAndCartIdAndCartRevision(
                customerId, request.cartId(), request.expectedRevision());
    }

    private CartCheckout evaluate(UUID customerId) {
        try {
            return carts.evaluateCheckout(customerId);
        } catch (BusinessException failure) {
            if (failure.getStatus() == HttpStatus.NOT_FOUND) {
                throw new OrderException(OrderError.QUOTE_CHANGED);
            }
            throw failure;
        }
    }

    private Optional<UUID> replay(UUID customerId, CheckoutRequest request) {
        return orders.findByCustomerIdAndCheckoutKey(customerId, request.checkoutKey()).map(order -> {
            order.requireSameRequest(request);
            return order.getId();
        });
    }

    private OrderResponse ownedOrder(UUID customerId, UUID id) {
        return orders.findByIdAndCustomerId(id, customerId)
                .orElseThrow(() -> new OrderException(OrderError.ORDER_NOT_FOUND))
                .response(Instant.now());
    }

    private UUID customer(UUID accountId) {
        return identities.findActiveCustomerIdByAccountId(accountId)
                .orElseThrow(() -> new OrderException(OrderError.ORDER_NOT_FOUND));
    }
}
