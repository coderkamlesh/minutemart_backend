package com.minutemart.quickcommerce.warehouse.internal.repository;

import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturnItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupplierReturnItemRepository extends JpaRepository<SupplierReturnItem, UUID> {
    List<SupplierReturnItem> findBySupplierReturnIdOrderByIdAsc(UUID supplierReturnId);
}
