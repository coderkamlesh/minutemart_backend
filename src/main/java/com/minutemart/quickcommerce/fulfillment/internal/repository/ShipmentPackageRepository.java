package com.minutemart.quickcommerce.fulfillment.internal.repository;

import com.minutemart.quickcommerce.fulfillment.internal.entity.ShipmentPackage;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PackageCustody;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShipmentPackageRepository extends JpaRepository<ShipmentPackage, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ShipmentPackage p where p.id = :id and p.storeId = :store")
    Optional<ShipmentPackage> lockForPickup(@Param("id") UUID id, @Param("store") UUID store);

    Optional<ShipmentPackage> findByTaskId(UUID taskId);
    Optional<ShipmentPackage> findByIdAndStoreId(UUID id, UUID storeId);
    Optional<ShipmentPackage> findByIdAndCustody(UUID id, PackageCustody custody);
    boolean existsByOperationIdOrPackageCode(UUID operationId, String packageCode);
    List<ShipmentPackage> findTop100ByCustodyOrderByIdAsc(PackageCustody custody);
    List<ShipmentPackage> findTop100ByCustodyAndIdGreaterThanOrderByIdAsc(PackageCustody custody, UUID cursor);
}
