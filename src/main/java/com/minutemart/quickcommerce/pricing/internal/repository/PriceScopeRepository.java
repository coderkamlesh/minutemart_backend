package com.minutemart.quickcommerce.pricing.internal.repository;

import com.minutemart.quickcommerce.pricing.internal.entity.PriceScope;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PriceScopeRepository extends JpaRepository<PriceScope, UUID> {

    @Modifying
    @Query(value = """
            INSERT INTO pricing.price_scope (id, store_id, sku_id, created_at)
            VALUES (:id, :storeId, :skuId, :createdAt)
            ON CONFLICT (store_id, sku_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("id") UUID id, @Param("storeId") UUID storeId, @Param("skuId") UUID skuId,
            @Param("createdAt") Instant createdAt);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from PriceScope s where s.storeId = :storeId and s.skuId = :skuId")
    Optional<PriceScope> findByStoreIdAndSkuIdForUpdate(@Param("storeId") UUID storeId,
            @Param("skuId") UUID skuId);
}
