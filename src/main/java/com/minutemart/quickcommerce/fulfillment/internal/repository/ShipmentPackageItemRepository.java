package com.minutemart.quickcommerce.fulfillment.internal.repository;

import com.minutemart.quickcommerce.fulfillment.internal.entity.ShipmentPackageItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShipmentPackageItemRepository extends JpaRepository<ShipmentPackageItem, UUID> {
    List<ShipmentPackageItem> findAllByPackageIdOrderByAllocationIdAsc(UUID packageId);
}
