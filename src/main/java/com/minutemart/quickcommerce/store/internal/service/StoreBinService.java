package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.store.internal.dto.BinDetails;
import com.minutemart.quickcommerce.store.internal.dto.BinPage;
import com.minutemart.quickcommerce.store.internal.dto.BinResponse;
import com.minutemart.quickcommerce.store.internal.dto.CreateBinRequest;
import com.minutemart.quickcommerce.store.internal.entity.StoreBin;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import com.minutemart.quickcommerce.store.internal.repository.StoreBinRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class StoreBinService {
    private final StoreBinRepository bins;
    private final StoreLocations locations;
    private final StoreCapacity capacity;

    public BinResponse create(UUID storeId, UUID zoneId, CreateBinRequest request, UUID actor) {
        var store = locations.lock(storeId);
        locations.zone(storeId, zoneId);
        var code = request.normalizedCode();
        if (bins.existsByZoneIdAndBinCode(zoneId, code)) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.BIN_CODE_EXISTS);
        }
        capacity.requireSpace(storeId, store.getStorageCapacityM3(), request.details().capacityM3());
        var bin = new StoreBin(zoneId, code, request.details(), actor);
        return BinResponse.from(bins.saveAndFlush(bin));
    }

    @Transactional(readOnly = true)
    public BinPage list(UUID storeId, UUID zoneId, DarkStoreStatus status, int page, int size) {
        locations.zone(storeId, zoneId);
        var result = bins.list(zoneId, status, DarkStorePaging.request(page, size));
        return new BinPage(result.getContent().stream().map(BinResponse::from).toList(),
                page, size, result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public BinResponse get(UUID storeId, UUID zoneId, UUID id) {
        locations.zone(storeId, zoneId);
        return BinResponse.from(find(zoneId, id));
    }

    public BinResponse update(UUID storeId, UUID zoneId, UUID id, long version, BinDetails details, UUID actor) {
        var store = locations.lock(storeId);
        locations.zone(storeId, zoneId);
        var bin = find(zoneId, id);
        StoreLocations.requireVersion(bin.getVersion(), version);
        var delta = details.capacityM3().subtract(bin.getCapacityM3());
        capacity.requireSpace(storeId, store.getStorageCapacityM3(), delta);
        bin.update(details, actor);
        bins.flush();
        return BinResponse.from(bin);
    }

    public BinResponse changeStatus(UUID storeId, UUID zoneId, UUID id, long version,
            DarkStoreStatus target, UUID actor) {
        var store = locations.lock(storeId);
        var zone = locations.zone(storeId, zoneId);
        var bin = find(zoneId, id);
        StoreLocations.requireVersion(bin.getVersion(), version);
        if (target == DarkStoreStatus.ACTIVE) {
            StoreLocations.requireActive(store.getStatus());
            StoreLocations.requireActive(zone.getStatus());
        }
        bin.changeStatus(target, actor);
        bins.flush();
        return BinResponse.from(bin);
    }

    private StoreBin find(UUID zoneId, UUID id) {
        return bins.findByIdAndZoneId(id, zoneId).orElseThrow(() ->
                new DarkStoreException(HttpStatus.NOT_FOUND, DarkStoreErrorCode.BIN_NOT_FOUND));
    }
}
