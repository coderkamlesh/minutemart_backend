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

    /**
     * Bounded page of published SKUs ordered by product name, then SKU ID.
     *
     * @throws IllegalArgumentException when the limit is outside 1-100 or the cursor is invalid
     */
    SkuCandidatePage findPublishedCandidates(SkuCandidateQuery query);
}
