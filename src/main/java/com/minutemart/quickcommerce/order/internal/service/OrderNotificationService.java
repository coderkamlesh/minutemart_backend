package com.minutemart.quickcommerce.order.internal.service;

import com.minutemart.quickcommerce.order.api.OrderNotificationApi;
import com.minutemart.quickcommerce.order.internal.entity.CustomerOrder;
import com.minutemart.quickcommerce.order.internal.repository.CustomerOrderRepository;
import java.util.Optional;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OrderNotificationService implements OrderNotificationApi {
    private final CustomerOrderRepository orders;

    @Override
    public Optional<Recipient> recipient(UUID orderId) {
        return orders.findById(orderId).flatMap(CustomerOrder::notificationRecipient);
    }
}
