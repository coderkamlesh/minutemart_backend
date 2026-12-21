package com.minutemart.quickcommerce.order.internal.service;

import com.minutemart.quickcommerce.cart.api.CartCheckout;
import com.minutemart.quickcommerce.inventory.api.StockReservationApi.ReservationResult;
import com.minutemart.quickcommerce.inventory.api.StockReservationApi.ReserveStockCommand;
import com.minutemart.quickcommerce.order.internal.dto.CheckoutRequest;
import com.minutemart.quickcommerce.order.internal.entity.CustomerOrder;
import com.minutemart.quickcommerce.order.internal.entity.OrderItem;
import com.minutemart.quickcommerce.order.internal.repository.CustomerOrderRepository;
import com.minutemart.quickcommerce.order.internal.repository.OrderItemRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OrderTransactions {
    private final CustomerOrderRepository orders;
    private final OrderItemRepository items;

    UUID create(UUID customerId, CheckoutRequest request, CartCheckout quote) {
        var order = orders.saveAndFlush(new CustomerOrder(customerId, request, quote, Instant.now()));
        items.saveAll(quote.lines().stream().map(line -> new OrderItem(order.getId(), line)).toList());
        return order.getId();
    }

    record Attempt(ReserveStockCommand command, boolean mayReserve) {}

    Optional<Attempt> claim(UUID id) {
        var order = orders.lockById(id);
        Instant now = Instant.now();
        if (order == null || !order.claim(now)) {
            return Optional.empty();
        }
        var lines = items.findAllByOrderIdOrderBySkuId(id).stream().map(OrderItem::packs).toList();
        var command = new ReserveStockCommand(id, order.getStoreId(), "order:" + id, lines);
        return Optional.of(new Attempt(command, order.canStartHold(now)));
    }

    void record(UUID id, ReservationResult result) {
        orders.lockById(id).recordHold(result, Instant.now());
    }

    void reject(UUID id) {
        orders.lockById(id).finishWithoutHold(Instant.now());
    }
}
