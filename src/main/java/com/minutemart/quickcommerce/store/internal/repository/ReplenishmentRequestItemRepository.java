package com.minutemart.quickcommerce.store.internal.repository;

import com.minutemart.quickcommerce.store.internal.entity.ReplenishmentRequestItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReplenishmentRequestItemRepository extends JpaRepository<ReplenishmentRequestItem, UUID> {
    List<ReplenishmentRequestItem> findByRequestIdOrderByLineNumberAsc(UUID requestId);
}
