package com.minutemart.quickcommerce.catalog.internal.repository;

import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.internal.entity.ProductSku;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductSkuRepository extends JpaRepository<ProductSku, UUID> {

    List<ProductSku> findAllByProductIdAndStatusOrderByCreatedAtAsc(UUID productId, SkuStatus status);

    List<ProductSku> findAllByProductIdOrderByCreatedAtAsc(UUID productId);

    List<ProductSku> findAllByProductIdInAndStatusOrderByCreatedAtAsc(
            Collection<UUID> productIds, SkuStatus status);

    boolean existsByIdAndStatus(UUID id, SkuStatus status);

    boolean existsBySkuCode(String skuCode);

    boolean existsBySkuCodeAndIdNot(String skuCode, UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ProductSku s where s.id = :skuId")
    Optional<ProductSku> findByIdForUpdate(@Param("skuId") UUID skuId);
}
