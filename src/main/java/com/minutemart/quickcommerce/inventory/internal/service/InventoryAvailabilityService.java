package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.api.InventoryAvailabilityApi;
import com.minutemart.quickcommerce.inventory.api.StockAvailability;
import com.minutemart.quickcommerce.inventory.internal.enums.StockLocationType;
import com.minutemart.quickcommerce.inventory.internal.repository.StockQueries;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class InventoryAvailabilityService implements InventoryAvailabilityApi {
    private final StockQueries stockQueries;

    @Override
    public Map<UUID, StockAvailability> warehouse(UUID warehouseId, Set<UUID> skuIds) {
        return available(StockLocationType.WAREHOUSE, warehouseId, skuIds);
    }

    @Override
    public Map<UUID, StockAvailability> store(UUID storeId, Set<UUID> skuIds) {
        return available(StockLocationType.STORE, storeId, skuIds);
    }

    private Map<UUID, StockAvailability> available(StockLocationType type, UUID referenceId, Set<UUID> skuIds) {
        Objects.requireNonNull(referenceId);
        var ids = Set.copyOf(skuIds);
        if (ids.isEmpty()) {
            return Map.of();
        }
        var result = new HashMap<UUID, StockAvailability>();
        for (var row : stockQueries.availability(type, referenceId, ids, InventoryDates.today())) {
            result.put(row.skuId(), row);
        }
        ids.forEach(id -> result.computeIfAbsent(id, key -> new StockAvailability(key, 0)));
        return Map.copyOf(result);
    }
}
