package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.internal.entity.StockTransferStatusHistory;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockTransferStatusHistoryRepository extends JpaRepository<StockTransferStatusHistory, UUID> {
    List<StockTransferStatusHistory> findByTransferIdOrderByTransferVersionDesc(UUID transferId);
}
