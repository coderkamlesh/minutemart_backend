package com.minutemart.quickcommerce.order.internal.service;

import com.minutemart.quickcommerce.customer.api.CustomerIdentityApi;
import com.minutemart.quickcommerce.order.api.OrderDeliveryApi;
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
class OrderDeliveryService implements OrderDeliveryApi {
    private final CustomerIdentityApi identities;
    private final CustomerOrderRepository orders;

    @Override
    public boolean owns(UUID accountId, UUID orderId) {
        return identities.findActiveCustomerIdByAccountId(accountId)
                .flatMap(customer -> orders.findByIdAndCustomerId(orderId, customer)).isPresent();
    }

    @Override
    public Optional<Destination> destination(UUID orderId, UUID storeId) {
        return orders.findById(orderId).filter(order -> order.getStoreId().equals(storeId))
                .flatMap(CustomerOrder::deliveryDestination);
    }
}
