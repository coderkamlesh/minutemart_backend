package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.store.api.StoreTransferApi;
import com.minutemart.quickcommerce.store.internal.enums.StaffDesignation;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StoreTransferService implements StoreTransferApi {
    private final StoreLocations stores;
    private final AssortmentEligibility eligibility;
    private final StoreStaffAccess access;

    @Override
    public Map<UUID, String> eligibleStorage(UUID storeId, Set<UUID> skuIds) {
        stores.lock(storeId);
        return eligibility.eligibleSnapshots(storeId, skuIds).entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, e -> e.getValue().storageType().name()));
    }

    @Override
    public void requireReceivingRead(UUID storeId, UUID accountId, Set<String> roles) {
        access.requireTransferRead(storeId, accountId, roles);
    }

    @Override
    public void requireReceiver(UUID storeId, UUID accountId, Set<String> roles) {
        access.requireAssignment(storeId, accountId, roles, StaffDesignation.RECEIVER);
    }

    @Override
    public void requireManager(UUID storeId, UUID accountId, Set<String> roles) {
        access.requireAssignment(storeId, accountId, roles, StaffDesignation.MANAGER);
    }
}
