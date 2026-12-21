package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.api.WarehouseEligibilityApi;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseStatus;
import com.minutemart.quickcommerce.warehouse.internal.repository.WarehouseRepository;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class WarehouseEligibilityService implements WarehouseEligibilityApi {
    private final WarehouseRepository warehouses;

    @Override
    @Transactional
    public boolean isActive(UUID warehouseId) {
        return warehouses.findByIdForUpdate(warehouseId)
                .filter(warehouse -> warehouse.getStatus() == WarehouseStatus.ACTIVE)
                .isPresent();
    }
}
