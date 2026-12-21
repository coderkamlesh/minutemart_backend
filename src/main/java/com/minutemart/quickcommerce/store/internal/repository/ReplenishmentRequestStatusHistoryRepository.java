package com.minutemart.quickcommerce.store.internal.repository;

import com.minutemart.quickcommerce.store.internal.entity.ReplenishmentRequestStatusHistory;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReplenishmentRequestStatusHistoryRepository extends JpaRepository<ReplenishmentRequestStatusHistory, UUID> {
    List<ReplenishmentRequestStatusHistory> findByRequestIdOrderByRequestVersionDesc(UUID requestId);
}
