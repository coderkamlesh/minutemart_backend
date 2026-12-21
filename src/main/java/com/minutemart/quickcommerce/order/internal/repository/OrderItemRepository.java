package com.minutemart.quickcommerce.order.internal.repository;

import com.minutemart.quickcommerce.order.internal.entity.OrderItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderItemRepository extends JpaRepository<OrderItem, UUID> {
    List<OrderItem> findAllByOrderIdOrderBySkuId(UUID orderId);
}
