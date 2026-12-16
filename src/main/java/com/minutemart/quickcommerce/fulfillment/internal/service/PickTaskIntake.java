package com.minutemart.quickcommerce.fulfillment.internal.service;

import com.minutemart.quickcommerce.fulfillment.internal.entity.PickTask;
import com.minutemart.quickcommerce.fulfillment.internal.repository.PickTaskRepository;
import com.minutemart.quickcommerce.order.api.OrderPickApi.PickSource;
import com.minutemart.quickcommerce.order.api.OrderPickApi;
import com.minutemart.quickcommerce.order.events.OrderConfirmed;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PickTaskIntake {
    private final OrderPickApi orders;
    private final PickTaskRepository tasks;

    @Transactional
    public void receive(OrderConfirmed event) {
        orders.confirmed(event.orderId())
                .filter(source -> source.storeId().equals(event.storeId())
                        && source.reservationId().equals(event.reservationId()))
                .filter(source -> !tasks.existsByOrderId(source.orderId()))
                .ifPresent(this::create);
    }

    @Transactional
    UUID backfill(UUID cursor) {
        var page = orders.confirmedAfter(cursor);
        if (page.isEmpty()) {
            return null;
        }
        var existing = tasks.knownOrders(page.stream().map(PickSource::orderId).toList());
        page.stream().filter(source -> !existing.contains(source.orderId())).forEach(this::create);
        return page.getLast().orderId();
    }

    private void create(PickSource source) {
        tasks.save(new PickTask(source, Instant.now()));
    }
}
