package com.minutemart.quickcommerce.warehouse.api;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public interface WarehouseTransferApi {
    void requireDispatchRead(UUID warehouseId, UUID accountId, Set<String> roles);

    void requireDispatcher(UUID warehouseId, UUID accountId, Set<String> roles);

    Map<UUID, String> activeBins(UUID warehouseId, Set<UUID> binIds);

    /** Cumulative dispatched cubic metres per bin, safe to redeliver out of order. */
    void releaseSpace(UUID warehouseId, Map<UUID, BigDecimal> totals, UUID actor);
}
