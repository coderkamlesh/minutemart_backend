package com.minutemart.quickcommerce.warehouse.api;

import java.util.Set;
import java.util.UUID;

public interface WarehouseManagerAccessApi {
    /** Verify the authenticated manager and lock the warehouse and account for this transaction. */
    void requireManager(UUID warehouseId, UUID accountId, Set<String> roles);
}
