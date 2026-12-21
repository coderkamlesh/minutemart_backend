package com.minutemart.quickcommerce.store.internal.repository;

import com.minutemart.quickcommerce.store.internal.entity.StoreOperationalHistory;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoreOperationalHistoryRepository extends JpaRepository<StoreOperationalHistory, UUID> {
}
