package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.dto.BinDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.BinPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.BinResponse;
import com.minutemart.quickcommerce.warehouse.internal.dto.CreateBinRequest;
import com.minutemart.quickcommerce.warehouse.internal.entity.WarehouseBin;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseStatus;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.WarehouseBinRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class WarehouseBinService {
    private final WarehouseBinRepository bins;
    private final StorageLocations locations;
    private final WarehouseCapacity capacity;

    public BinResponse create(UUID warehouseId, UUID zoneId, CreateBinRequest request, UUID actor) {
        var warehouse = locations.lock(warehouseId);
        locations.zone(warehouseId, zoneId);
        var code = request.normalizedCode();
        if (bins.existsByZoneIdAndBinCode(zoneId, code)) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.BIN_CODE_EXISTS);
        }
        capacity.requireSpace(warehouseId, warehouse.getStorageCapacityM3(), request.details().capacityM3());
        var bin = new WarehouseBin(zoneId, code, request.details(), actor);
        return BinResponse.from(bins.saveAndFlush(bin));
    }

    @Transactional(readOnly = true)
    public BinPage list(UUID warehouseId, UUID zoneId, WarehouseStatus status, int page, int size) {
        locations.zone(warehouseId, zoneId);
        var result = bins.list(zoneId, status, WarehousePaging.request(page, size));
        return new BinPage(result.getContent().stream().map(BinResponse::from).toList(),
                page, size, result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public BinResponse get(UUID warehouseId, UUID zoneId, UUID id) {
        locations.zone(warehouseId, zoneId);
        return BinResponse.from(find(zoneId, id));
    }

    public BinResponse update(UUID warehouseId, UUID zoneId, UUID id, long version, BinDetails details, UUID actor) {
        var warehouse = locations.lock(warehouseId);
        locations.zone(warehouseId, zoneId);
        var bin = find(zoneId, id);
        StorageLocations.requireVersion(bin.getVersion(), version);
        var delta = details.capacityM3().subtract(bin.getCapacityM3());
        capacity.requireSpace(warehouseId, warehouse.getStorageCapacityM3(), delta);
        bin.update(details, actor);
        bins.flush();
        return BinResponse.from(bin);
    }

    public BinResponse changeStatus(UUID warehouseId, UUID zoneId, UUID id, long version,
            WarehouseStatus target, UUID actor) {
        var warehouse = locations.lock(warehouseId);
        var zone = locations.zone(warehouseId, zoneId);
        var bin = find(zoneId, id);
        StorageLocations.requireVersion(bin.getVersion(), version);
        if (target == WarehouseStatus.ACTIVE) {
            StorageLocations.requireActive(warehouse.getStatus());
            StorageLocations.requireActive(zone.getStatus());
        }
        bin.changeStatus(target, actor);
        bins.flush();
        return BinResponse.from(bin);
    }

    private WarehouseBin find(UUID zoneId, UUID id) {
        return bins.findByIdAndZoneId(id, zoneId).orElseThrow(() ->
                new WarehouseException(HttpStatus.NOT_FOUND, WarehouseErrorCode.BIN_NOT_FOUND));
    }
}
