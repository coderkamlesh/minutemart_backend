package com.minutemart.quickcommerce.store.internal.repository;

import com.minutemart.quickcommerce.store.internal.entity.StoreOperatingHour;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoreOperatingHourRepository extends JpaRepository<StoreOperatingHour, UUID> {
    List<StoreOperatingHour> findAllByStoreId(UUID storeId);

    List<StoreOperatingHour> findAllByStoreIdIn(Set<UUID> storeIds);
}
