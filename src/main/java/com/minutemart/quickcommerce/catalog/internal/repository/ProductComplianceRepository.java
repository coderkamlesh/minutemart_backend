package com.minutemart.quickcommerce.catalog.internal.repository;

import com.minutemart.quickcommerce.catalog.internal.entity.ProductCompliance;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductComplianceRepository extends JpaRepository<ProductCompliance, UUID> {

    Optional<ProductCompliance> findByProductId(UUID productId);

    List<ProductCompliance> findAllByProductIdIn(Collection<UUID> productIds);
}
