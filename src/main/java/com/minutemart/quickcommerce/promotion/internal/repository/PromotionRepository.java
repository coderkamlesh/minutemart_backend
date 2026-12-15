package com.minutemart.quickcommerce.promotion.internal.repository;

import com.minutemart.quickcommerce.promotion.internal.entity.Promotion;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionStatus;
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

public interface PromotionRepository extends JpaRepository<Promotion, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Promotion p where p.id = :id")
    Optional<Promotion> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
            select p from Promotion p
            where p.storeId = :storeId and p.skuId in :skuIds
              and p.status = :status
              and p.effectiveFrom <= :asOf
              and (p.effectiveUntil is null or p.effectiveUntil > :asOf)
            """)
    List<Promotion> findEffective(@Param("storeId") UUID storeId, @Param("skuIds") Set<UUID> skuIds,
            @Param("asOf") Instant asOf, @Param("status") PromotionStatus status);

    @Query("""
            select p from Promotion p
            where (:storeId is null or p.storeId = :storeId)
              and (:skuId is null or p.skuId = :skuId)
              and (:status is null or p.status = :status)
            order by p.effectiveFrom desc, p.id
            """)
    Page<Promotion> list(@Param("storeId") UUID storeId, @Param("skuId") UUID skuId,
            @Param("status") PromotionStatus status, Pageable pageable);
}
