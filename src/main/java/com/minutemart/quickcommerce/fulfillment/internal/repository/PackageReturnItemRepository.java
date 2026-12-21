package com.minutemart.quickcommerce.fulfillment.internal.repository;

import com.minutemart.quickcommerce.fulfillment.internal.entity.PackageReturnItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PackageReturnItemRepository extends JpaRepository<PackageReturnItem, UUID> {
    List<PackageReturnItem> findAllByPackageIdOrderByCreatedAtAscIdAsc(UUID packageId);
}
