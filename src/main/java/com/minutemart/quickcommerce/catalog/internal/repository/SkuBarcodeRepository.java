package com.minutemart.quickcommerce.catalog.internal.repository;

import com.minutemart.quickcommerce.catalog.internal.entity.SkuBarcode;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SkuBarcodeRepository extends JpaRepository<SkuBarcode, UUID> {

    List<SkuBarcode> findAllBySkuIdOrderByCreatedAtAsc(UUID skuId);

    List<SkuBarcode> findAllBySkuIdInOrderByCreatedAtAsc(Collection<UUID> skuIds);

    Optional<SkuBarcode> findByIdAndSkuId(UUID id, UUID skuId);

    Optional<SkuBarcode> findByBarcode(String barcode);

    boolean existsByBarcode(String barcode);
}
