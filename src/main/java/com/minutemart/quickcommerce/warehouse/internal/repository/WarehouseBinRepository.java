package com.minutemart.quickcommerce.warehouse.internal.repository;

import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.warehouse.internal.entity.WarehouseBin;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseStatus;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WarehouseBinRepository extends JpaRepository<WarehouseBin, UUID> {
    Optional<WarehouseBin> findByIdAndZoneId(UUID id, UUID zoneId);

    boolean existsByZoneIdAndBinCode(UUID zoneId, String binCode);

    boolean existsByZoneIdAndOccupiedVolumeM3GreaterThan(UUID zoneId, BigDecimal volume);

    @Query("""
            select b from WarehouseBin b where b.id in :ids and b.status = :active
            and b.zoneId in (select z.id from WarehouseZone z where z.warehouseId = :warehouse and z.status = :active)
            """)
    List<WarehouseBin> activeBins(@Param("warehouse") UUID warehouseId, @Param("ids") Set<UUID> ids,
            @Param("active") WarehouseStatus active);

    @Query("""
            select b from WarehouseBin b where b.status = :active and b.capacityM3 - b.occupiedVolumeM3 >= :volume
            and b.zoneId in (select z.id from WarehouseZone z where z.warehouseId = :warehouse
                and z.status = :active and z.storageType = :storage)
            order by b.zoneId, b.binCode
            """)
    Page<WarehouseBin> eligible(@Param("warehouse") UUID warehouseId, @Param("active") WarehouseStatus active,
            @Param("storage") StorageType storage, @Param("volume") BigDecimal volume, Pageable pageable);

    @Query("""
            select x from WarehouseBin x
            where x.zoneId = :parent and (:status is null or x.status = :status)
            order by x.binCode
            """)
    Page<WarehouseBin> list(@Param("parent") UUID parent, @Param("status") WarehouseStatus status, Pageable pageable);

    @Query("""
            select sum(b.capacityM3) from WarehouseBin b
            where b.zoneId in (select z.id from WarehouseZone z where z.warehouseId = :warehouseId)
            """)
    Optional<BigDecimal> allocatedCapacity(@Param("warehouseId") UUID warehouseId);
}
