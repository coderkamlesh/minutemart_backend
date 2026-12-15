package com.minutemart.quickcommerce.warehouse.internal.repository;

import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrderItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PurchaseOrderItemRepository extends JpaRepository<PurchaseOrderItem, UUID> {
    List<PurchaseOrderItem> findByPurchaseOrderIdOrderByLineNumberAsc(UUID purchaseOrderId);
}
