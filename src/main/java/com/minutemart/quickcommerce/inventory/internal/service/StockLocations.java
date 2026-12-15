package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.enums.StockLocationType;
import com.minutemart.quickcommerce.inventory.internal.repository.StockLocationRepository;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StockLocations {
    private final StockLocationRepository locations;

    @Transactional
    public UUID resolve(StockLocationType type, UUID referenceId) {
        locations.ensureLocation(UUID.randomUUID(), type.name(), referenceId);
        // Read the winning ID even when another transaction inserted this location first.
        return locations.locationId(type, referenceId);
    }
}
