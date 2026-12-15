package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.api.WarehouseTransferApi;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReceivingActor;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseStatus;
import com.minutemart.quickcommerce.warehouse.internal.repository.WarehouseBinRepository;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class WarehouseTransferService implements WarehouseTransferApi {
    private final StorageLocations locations;
    private final WarehouseStaffAccess staff;
    private final WarehouseBinRepository bins;

    @Override
    public void requireDispatchRead(UUID warehouseId, UUID accountId, Set<String> roles) {
        staff.requireDispatchRead(warehouseId, new ReceivingActor(accountId, roles));
    }

    @Override
    public void requireDispatcher(UUID warehouseId, UUID accountId, Set<String> roles) {
        staff.requireDispatcher(warehouseId, new ReceivingActor(accountId, roles));
    }

    @Override
    public Map<UUID, String> activeBins(UUID warehouseId, Set<UUID> binIds) {
        if (binIds.isEmpty() || locations.lock(warehouseId).getStatus() != WarehouseStatus.ACTIVE) {
            return Map.of();
        }
        var result = new HashMap<UUID, String>();
        var storage = new HashMap<UUID, String>();
        for (var bin : bins.activeBins(warehouseId, binIds, WarehouseStatus.ACTIVE)) {
            var type = storage.computeIfAbsent(bin.getZoneId(),
                    id -> locations.zone(warehouseId, id).getStorageType().name());
            result.put(bin.getId(), type);
        }
        return Map.copyOf(result);
    }

    @Override
    public void releaseSpace(UUID warehouseId, Map<UUID, BigDecimal> totals, UUID actor) {
        locations.lock(warehouseId);
        var affected = bins.findAllById(totals.keySet());
        if (affected.size() != totals.size()) {
            throw new IllegalStateException("Dispatch references missing bins");
        }
        for (var bin : affected) {
            locations.zone(warehouseId, bin.getZoneId());
            bin.releaseDispatched(totals.get(bin.getId()), actor);
        }
    }
}
