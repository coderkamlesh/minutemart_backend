package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.store.internal.dto.ZoneDetails;
import com.minutemart.quickcommerce.store.internal.dto.ZonePage;
import com.minutemart.quickcommerce.store.internal.dto.ZoneResponse;
import com.minutemart.quickcommerce.store.internal.dto.CreateZoneRequest;
import com.minutemart.quickcommerce.store.internal.entity.StoreZone;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import com.minutemart.quickcommerce.store.internal.repository.StoreBinRepository;
import com.minutemart.quickcommerce.store.internal.repository.StoreZoneRepository;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class StoreZoneService {
    private final StoreZoneRepository zones;
    private final StoreBinRepository bins;
    private final StoreLocations locations;

    public ZoneResponse create(UUID storeId, CreateZoneRequest request, UUID actor) {
        locations.lock(storeId);
        var code = request.normalizedCode();
        if (zones.existsByStoreIdAndCode(storeId, code)) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.ZONE_CODE_EXISTS);
        }
        var zone = new StoreZone(storeId, code, request.details(), actor);
        return ZoneResponse.from(zones.saveAndFlush(zone));
    }

    @Transactional(readOnly = true)
    public ZonePage list(UUID storeId, DarkStoreStatus status, int page, int size) {
        locations.find(storeId);
        var result = zones.list(storeId, status, DarkStorePaging.request(page, size));
        return new ZonePage(result.getContent().stream().map(ZoneResponse::from).toList(),
                page, size, result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public ZoneResponse get(UUID storeId, UUID id) {
        return ZoneResponse.from(locations.zone(storeId, id));
    }

    public ZoneResponse update(UUID storeId, UUID id, long version, ZoneDetails details, UUID actor) {
        locations.lock(storeId);
        var zone = locations.zone(storeId, id);
        StoreLocations.requireVersion(zone.getVersion(), version);
        if (zone.getStorageType() != details.storageType()) {
            requireEmpty(id);
        }
        zone.update(details, actor);
        zones.flush();
        return ZoneResponse.from(zone);
    }

    public ZoneResponse changeStatus(UUID storeId, UUID id, long version,
            DarkStoreStatus target, UUID actor) {
        var store = locations.lock(storeId);
        var zone = locations.zone(storeId, id);
        StoreLocations.requireVersion(zone.getVersion(), version);
        if (target == DarkStoreStatus.ACTIVE) {
            StoreLocations.requireActive(store.getStatus());
        } else if (target == DarkStoreStatus.INACTIVE) {
            requireEmpty(id);
        }
        zone.changeStatus(target, actor);
        zones.flush();
        return ZoneResponse.from(zone);
    }

    private void requireEmpty(UUID zoneId) {
        if (bins.existsByZoneIdAndOccupiedVolumeM3GreaterThan(zoneId, BigDecimal.ZERO)) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.ZONE_STORAGE_IN_USE);
        }
    }
}
