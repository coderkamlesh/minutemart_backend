package com.minutemart.quickcommerce.warehouse.internal.repository;

import com.minutemart.quickcommerce.warehouse.internal.entity.WarehouseStaffHistory;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WarehouseStaffHistoryRepository extends JpaRepository<WarehouseStaffHistory, UUID> {
}
