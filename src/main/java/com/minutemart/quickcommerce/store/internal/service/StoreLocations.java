package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.store.internal.entity.DarkStore;
import com.minutemart.quickcommerce.store.internal.entity.StoreZone;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import com.minutemart.quickcommerce.store.internal.repository.DarkStoreRepository;
import com.minutemart.quickcommerce.store.internal.repository.StoreZoneRepository;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StoreLocations {
    private final DarkStoreRepository stores;
    private final StoreZoneRepository zones;

    DarkStore find(UUID storeId) {
        return stores.findById(storeId).orElseThrow(() ->
                new DarkStoreException(HttpStatus.NOT_FOUND, DarkStoreErrorCode.STORE_NOT_FOUND));
    }

    // Lock the root before reading child state for any layout change.
    DarkStore lock(UUID storeId) {
        return stores.findByIdForUpdate(storeId).orElseThrow(() ->
                new DarkStoreException(HttpStatus.NOT_FOUND, DarkStoreErrorCode.STORE_NOT_FOUND));
    }

    StoreZone zone(UUID storeId, UUID zoneId) {
        return zones.findByIdAndStoreId(zoneId, storeId).orElseThrow(() ->
                new DarkStoreException(HttpStatus.NOT_FOUND, DarkStoreErrorCode.ZONE_NOT_FOUND));
    }

    static void requireActive(DarkStoreStatus parent) {
        if (parent != DarkStoreStatus.ACTIVE) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.STORAGE_PARENT_INACTIVE);
        }
    }

    static void requireVersion(long actual, long expected) {
        if (actual != expected) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.STORE_VERSION_CONFLICT);
        }
    }
}
