package com.minutemart.quickcommerce.catalog.internal.repository;

import com.minutemart.quickcommerce.catalog.internal.entity.SkuImage;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SkuImageRepository extends JpaRepository<SkuImage, UUID> {

    List<SkuImage> findAllBySkuIdOrderByPrimaryImageDescDisplayOrderAsc(UUID skuId);

    List<SkuImage> findAllBySkuIdInOrderByPrimaryImageDescDisplayOrderAsc(Collection<UUID> skuIds);

    Optional<SkuImage> findByIdAndSkuId(UUID id, UUID skuId);

    Optional<SkuImage> findBySkuIdAndPrimaryImageTrue(UUID skuId);

    Optional<SkuImage> findFirstBySkuIdAndIdNotOrderByDisplayOrderAscCreatedAtAsc(UUID skuId, UUID excludedId);

    long countBySkuId(UUID skuId);
}
