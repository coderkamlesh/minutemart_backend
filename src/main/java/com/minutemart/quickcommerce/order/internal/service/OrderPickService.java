package com.minutemart.quickcommerce.order.internal.service;

import com.minutemart.quickcommerce.order.api.OrderPickApi;
import com.minutemart.quickcommerce.order.internal.entity.CustomerOrder;
import com.minutemart.quickcommerce.order.internal.enums.OrderStatus;
import com.minutemart.quickcommerce.order.internal.repository.CustomerOrderRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OrderPickService implements OrderPickApi {
    private final CustomerOrderRepository orders;

    @Override
    public Optional<PickSource> confirmed(UUID orderId) {
        return orders.findById(orderId).flatMap(CustomerOrder::pickSource);
    }

    @Override
    public List<PickSource> confirmedAfter(UUID cursor) {
        var rows = cursor == null
                ? orders.findTop100ByStatusOrderByIdAsc(OrderStatus.CONFIRMED)
                : orders.findTop100ByStatusAndIdGreaterThanOrderByIdAsc(OrderStatus.CONFIRMED, cursor);
        return rows.stream().map(CustomerOrder::pickSource).flatMap(Optional::stream).toList();
    }

    @Override
    @Transactional
    public ClaimResult claimPick(UUID orderId, UUID storeId, UUID reservationId, UUID taskId, UUID accountId) {
        var order = orders.lockById(orderId);
        return order == null ? ClaimResult.REJECTED
                : order.claimPick(storeId, reservationId, taskId, accountId, Instant.now());
    }
}
