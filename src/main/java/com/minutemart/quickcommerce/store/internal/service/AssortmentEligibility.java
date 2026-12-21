package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.catalog.api.CatalogSkuApi;
import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.store.api.StoreAssortmentApi;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import com.minutemart.quickcommerce.store.internal.repository.StoreAssortmentRepository;
import com.minutemart.quickcommerce.store.internal.repository.StoreStorageQueries;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class AssortmentEligibility implements StoreAssortmentApi {
    private final CatalogSkuApi catalog;
    private final StoreStorageQueries storeStorageQueries;
    private final StoreAssortmentRepository assortment;

    void requireListable(UUID storeId, UUID skuId) {
        var sku = catalog.findSku(skuId).filter(item -> item.status() == SkuStatus.ACTIVE)
                .orElseThrow(() -> new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.ASSORTMENT_SKU_INACTIVE));
        if (!storeStorageQueries.usableTypes(storeId, DarkStoreStatus.ACTIVE).contains(sku.storageType())) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.ASSORTMENT_STORAGE_UNAVAILABLE);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Set<UUID> eligibleSkuIds(UUID storeId, Set<UUID> candidates) {
        return eligibleSnapshots(storeId, candidates).keySet();
    }

    Map<UUID, SkuSnapshot> eligibleSnapshots(UUID storeId, Set<UUID> candidates) {
        if (candidates.isEmpty()) {
            return Map.of();
        }
        var listed = Set.copyOf(assortment.listedIds(storeId, candidates));
        if (listed.isEmpty()) {
            return Map.of();
        }
        var types = storeStorageQueries.usableTypes(storeId, DarkStoreStatus.ACTIVE);
        return catalog.findSkusByIds(listed).values().stream()
                .filter(sku -> sku.status() == SkuStatus.ACTIVE && types.contains(sku.storageType()))
                .collect(Collectors.toUnmodifiableMap(SkuSnapshot::id, sku -> sku));
    }
}
