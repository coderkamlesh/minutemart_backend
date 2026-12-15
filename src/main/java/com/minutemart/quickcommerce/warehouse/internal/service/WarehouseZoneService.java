package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.dto.ZoneDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.ZonePage;
import com.minutemart.quickcommerce.warehouse.internal.dto.ZoneResponse;
import com.minutemart.quickcommerce.warehouse.internal.dto.CreateZoneRequest;
import com.minutemart.quickcommerce.warehouse.internal.entity.WarehouseZone;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseStatus;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.WarehouseBinRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.WarehouseZoneRepository;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class WarehouseZoneService {
    private final WarehouseZoneRepository zones;
    private final WarehouseBinRepository bins;
    private final StorageLocations locations;

    public ZoneResponse create(UUID warehouseId, CreateZoneRequest request, UUID actor) {
        locations.lock(warehouseId);
        var code = request.normalizedCode();
        if (zones.existsByWarehouseIdAndCode(warehouseId, code)) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.ZONE_CODE_EXISTS);
        }
        var zone = new WarehouseZone(warehouseId, code, request.details(), actor);
        return ZoneResponse.from(zones.saveAndFlush(zone));
    }

    @Transactional(readOnly = true)
    public ZonePage list(UUID warehouseId, WarehouseStatus status, int page, int size) {
        locations.find(warehouseId);
        var result = zones.list(warehouseId, status, WarehousePaging.request(page, size));
        return new ZonePage(result.getContent().stream().map(ZoneResponse::from).toList(),
                page, size, result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public ZoneResponse get(UUID warehouseId, UUID id) {
        return ZoneResponse.from(locations.zone(warehouseId, id));
    }

    public ZoneResponse update(UUID warehouseId, UUID id, long version, ZoneDetails details, UUID actor) {
        locations.lock(warehouseId);
        var zone = locations.zone(warehouseId, id);
        StorageLocations.requireVersion(zone.getVersion(), version);
        if (zone.getStorageType() != details.storageType()
                && bins.existsByZoneIdAndOccupiedVolumeM3GreaterThan(id, BigDecimal.ZERO)) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.ZONE_STORAGE_IN_USE);
        }
        zone.update(details, actor);
        zones.flush();
        return ZoneResponse.from(zone);
    }

    public ZoneResponse changeStatus(UUID warehouseId, UUID id, long version,
            WarehouseStatus target, UUID actor) {
        var warehouse = locations.lock(warehouseId);
        var zone = locations.zone(warehouseId, id);
        StorageLocations.requireVersion(zone.getVersion(), version);
        if (target == WarehouseStatus.ACTIVE) {
            StorageLocations.requireActive(warehouse.getStatus());
        }
        zone.changeStatus(target, actor);
        zones.flush();
        return ZoneResponse.from(zone);
    }
}
