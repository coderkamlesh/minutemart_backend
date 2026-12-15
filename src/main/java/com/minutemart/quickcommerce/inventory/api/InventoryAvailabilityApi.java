package com.minutemart.quickcommerce.inventory.api;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Physical availability only. Missing locations and SKUs return zero without creating stock. */
public interface InventoryAvailabilityApi {
    Map<UUID, StockAvailability> warehouse(UUID warehouseId, Set<UUID> skuIds);

    Map<UUID, StockAvailability> store(UUID storeId, Set<UUID> skuIds);

    default StockAvailability warehouse(UUID warehouseId, UUID skuId) {
        return warehouse(warehouseId, Set.of(skuId)).get(skuId);
    }

    default StockAvailability store(UUID storeId, UUID skuId) {
        return store(storeId, Set.of(skuId)).get(skuId);
    }
}
