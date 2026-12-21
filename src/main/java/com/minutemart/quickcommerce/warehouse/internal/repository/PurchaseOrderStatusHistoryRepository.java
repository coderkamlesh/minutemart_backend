package com.minutemart.quickcommerce.warehouse.internal.repository;

import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrderStatusHistory;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PurchaseOrderStatusHistoryRepository extends JpaRepository<PurchaseOrderStatusHistory, UUID> {
    List<PurchaseOrderStatusHistory> findByPurchaseOrderIdOrderByOrderVersionDesc(UUID purchaseOrderId);
}
