package com.minutemart.quickcommerce.warehouse.api;

import java.util.UUID;

public interface WarehouseEligibilityApi {
    boolean isActive(UUID warehouseId);
}
