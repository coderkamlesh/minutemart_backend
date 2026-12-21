package com.minutemart.quickcommerce.order.internal.service;

import com.minutemart.quickcommerce.order.api.OrderReturnApi;
import com.minutemart.quickcommerce.order.internal.repository.CustomerOrderRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OrderReturnService implements OrderReturnApi {
    private final CustomerOrderRepository orders;

    @Override
    @Transactional
    public void recordReturn(UUID orderId, UUID packageId) {
        var order = orders.lockById(orderId);
        if (order != null) {
            order.returnPackage(Instant.now());
        }
    }
}
