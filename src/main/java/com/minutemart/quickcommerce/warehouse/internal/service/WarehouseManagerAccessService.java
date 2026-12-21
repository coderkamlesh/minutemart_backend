package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.api.WarehouseManagerAccessApi;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReceivingActor;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class WarehouseManagerAccessService implements WarehouseManagerAccessApi {
    private final WarehouseStaffAccess access;

    @Override
    @Transactional
    public void requireManager(UUID warehouseId, UUID accountId, Set<String> roles) {
        access.requireManager(warehouseId, new ReceivingActor(accountId, roles));
    }
}
