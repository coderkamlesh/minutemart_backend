package com.minutemart.quickcommerce.warehouse.internal.repository;

import com.minutemart.quickcommerce.warehouse.internal.entity.WarehouseZone;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseStatus;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WarehouseZoneRepository extends JpaRepository<WarehouseZone, UUID> {
    Optional<WarehouseZone> findByIdAndWarehouseId(UUID id, UUID warehouseId);

    List<WarehouseZone> findByWarehouseIdAndIdIn(UUID warehouseId, Set<UUID> ids);

    boolean existsByWarehouseIdAndCode(UUID warehouseId, String code);

    @Query("""
            select x from WarehouseZone x
            where x.warehouseId = :parent and (:status is null or x.status = :status)
            order by x.code
            """)
    Page<WarehouseZone> list(@Param("parent") UUID parent, @Param("status") WarehouseStatus status, Pageable pageable);
}
