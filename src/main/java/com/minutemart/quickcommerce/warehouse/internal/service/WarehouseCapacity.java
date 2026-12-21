package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.WarehouseCapacityQueries;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class WarehouseCapacity {
    private final WarehouseCapacityQueries warehouseCapacityQueries;

    // Called under the warehouse lock, before mutating the managed bin.
    void requireSpace(UUID warehouseId, BigDecimal limit, BigDecimal delta) {
        var allocated = warehouseCapacityQueries.allocatedCapacity(warehouseId).orElse(BigDecimal.ZERO);
        if (allocated.add(delta).compareTo(limit) > 0) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.WAREHOUSE_CAPACITY_EXCEEDED);
        }
    }
}
