package com.minutemart.quickcommerce.store.internal.repository;

import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.store.internal.entity.StoreZone;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoreZoneRepository extends JpaRepository<StoreZone, UUID> {
    Optional<StoreZone> findByIdAndStoreId(UUID id, UUID storeId);

    boolean existsByStoreIdAndCode(UUID storeId, String code);

    @Query("""
            select distinct z.storageType from StoreZone z
            where z.storeId = :storeId and z.status = :active
              and exists (select b.id from StoreBin b where b.zoneId = z.id and b.status = :active)
              and exists (select s.id from DarkStore s where s.id = z.storeId and s.status = :active)
            """)
    List<StorageType> usableTypes(@Param("storeId") UUID storeId, @Param("active") DarkStoreStatus active);

    @Query("""
            select x from StoreZone x
            where x.storeId = :parent and (:status is null or x.status = :status)
            order by x.code
            """)
    Page<StoreZone> list(@Param("parent") UUID parent, @Param("status") DarkStoreStatus status, Pageable pageable);
}
