package com.minutemart.quickcommerce.store.internal.repository;

import com.minutemart.quickcommerce.store.internal.entity.StoreBin;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoreBinRepository extends JpaRepository<StoreBin, UUID> {
    Optional<StoreBin> findByIdAndZoneId(UUID id, UUID zoneId);

    boolean existsByZoneIdAndBinCode(UUID zoneId, String binCode);

    boolean existsByZoneIdAndOccupiedVolumeM3GreaterThan(UUID zoneId, BigDecimal volume);

    @Query("""
            select x from StoreBin x
            where x.zoneId = :parent and (:status is null or x.status = :status)
            order by x.binCode
            """)
    Page<StoreBin> list(@Param("parent") UUID parent, @Param("status") DarkStoreStatus status, Pageable pageable);

    @Query("""
            select sum(b.capacityM3) from StoreBin b
            where b.zoneId in (select z.id from StoreZone z where z.storeId = :storeId)
            """)
    Optional<BigDecimal> allocatedCapacity(@Param("storeId") UUID storeId);
}
