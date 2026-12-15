package com.minutemart.quickcommerce.pricing.internal.repository;

import com.minutemart.quickcommerce.pricing.internal.entity.SkuPrice;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SkuPriceRepository extends JpaRepository<SkuPrice, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from SkuPrice p where p.id = :id")
    Optional<SkuPrice> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
            select p from SkuPrice p
            where p.storeId = :storeId and p.skuId in :skuIds
              and p.effectiveFrom <= :asOf
              and (p.effectiveUntil is null or p.effectiveUntil > :asOf)
            """)
    List<SkuPrice> findEffective(@Param("storeId") UUID storeId, @Param("skuIds") Set<UUID> skuIds,
            @Param("asOf") Instant asOf);

    @Query("""
            select p from SkuPrice p
            where (:storeId is null or p.storeId = :storeId)
              and (:skuId is null or p.skuId = :skuId)
            order by p.effectiveFrom desc, p.id
            """)
    Page<SkuPrice> list(@Param("storeId") UUID storeId, @Param("skuId") UUID skuId, Pageable pageable);
}
