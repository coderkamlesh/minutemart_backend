package com.minutemart.quickcommerce.store.internal.repository;

import com.minutemart.quickcommerce.store.internal.entity.StoreStaffHistory;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoreStaffHistoryRepository extends JpaRepository<StoreStaffHistory, UUID> {
}
