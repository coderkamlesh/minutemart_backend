package com.minutemart.quickcommerce.catalog.internal.repository;

import com.minutemart.quickcommerce.catalog.internal.entity.SkuAttribute;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SkuAttributeRepository extends JpaRepository<SkuAttribute, UUID> {

    List<SkuAttribute> findAllBySkuId(UUID skuId);

    List<SkuAttribute> findAllBySkuIdIn(Collection<UUID> skuIds);

    Optional<SkuAttribute> findBySkuIdAndAttributeId(UUID skuId, UUID attributeId);

    boolean existsByAttributeId(UUID attributeId);
}
