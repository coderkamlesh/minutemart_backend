package com.minutemart.quickcommerce.catalog.api;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface CatalogSkuApi {

    Optional<SkuSnapshot> findSku(UUID skuId);

    Optional<SkuSnapshot> findSkuByBarcode(String barcode);

    Map<UUID, SkuSnapshot> findSkusByIds(Set<UUID> skuIds);

    boolean existsActiveSku(UUID skuId);
}
