package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.entity.Warehouse;
import com.minutemart.quickcommerce.warehouse.internal.entity.WarehouseZone;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseStatus;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.WarehouseRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.WarehouseZoneRepository;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StorageLocations {
    private final WarehouseRepository warehouses;
    private final WarehouseZoneRepository zones;

    Warehouse find(UUID warehouseId) {
        return warehouses.findById(warehouseId).orElseThrow(() ->
                new WarehouseException(HttpStatus.NOT_FOUND, WarehouseErrorCode.WAREHOUSE_NOT_FOUND));
    }

    // Lock the root before reading child state for any layout change.
    Warehouse lock(UUID warehouseId) {
        return warehouses.findByIdForUpdate(warehouseId).orElseThrow(() ->
                new WarehouseException(HttpStatus.NOT_FOUND, WarehouseErrorCode.WAREHOUSE_NOT_FOUND));
    }

    WarehouseZone zone(UUID warehouseId, UUID zoneId) {
        return zones.findByIdAndWarehouseId(zoneId, warehouseId).orElseThrow(() ->
                new WarehouseException(HttpStatus.NOT_FOUND, WarehouseErrorCode.ZONE_NOT_FOUND));
    }

    static void requireActive(WarehouseStatus parent) {
        if (parent != WarehouseStatus.ACTIVE) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.STORAGE_PARENT_INACTIVE);
        }
    }

    static void requireVersion(long actual, long expected) {
        if (actual != expected) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.WAREHOUSE_VERSION_CONFLICT);
        }
    }
}
