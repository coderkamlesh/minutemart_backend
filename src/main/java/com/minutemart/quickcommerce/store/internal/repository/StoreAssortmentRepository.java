package com.minutemart.quickcommerce.store.internal.repository;

import com.minutemart.quickcommerce.store.internal.entity.StoreAssortment;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoreAssortmentRepository extends JpaRepository<StoreAssortment, UUID> {
    Optional<StoreAssortment> findByStoreIdAndSkuId(UUID storeId, UUID skuId);

    @Query("""
            select a from StoreAssortment a
            where a.storeId = :storeId and (:listed is null or a.listed = :listed)
            order by a.createdAt desc, a.id
            """)
    Page<StoreAssortment> list(@Param("storeId") UUID storeId, @Param("listed") Boolean listed, Pageable page);

    @Query("""
            select a.skuId from StoreAssortment a
            where a.storeId = :storeId and a.listed = true and a.skuId in :ids
            """)
    List<UUID> listedIds(@Param("storeId") UUID storeId, @Param("ids") Set<UUID> ids);
}
