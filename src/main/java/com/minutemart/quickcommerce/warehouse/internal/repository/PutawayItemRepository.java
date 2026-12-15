package com.minutemart.quickcommerce.warehouse.internal.repository;

import com.minutemart.quickcommerce.warehouse.internal.entity.PutawayItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PutawayItemRepository extends JpaRepository<PutawayItem, UUID> {
    List<PutawayItem> findByPutawayIdOrderByLineNumberAsc(UUID putawayId);
}
