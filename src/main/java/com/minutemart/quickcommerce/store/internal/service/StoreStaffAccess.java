package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.identity.api.StoreStaffAccountApi;
import com.minutemart.quickcommerce.store.internal.dto.StoreActor;
import com.minutemart.quickcommerce.store.internal.entity.DarkStore;
import com.minutemart.quickcommerce.store.internal.enums.StaffDesignation;
import com.minutemart.quickcommerce.store.internal.enums.StaffStatus;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import com.minutemart.quickcommerce.store.internal.repository.StoreStaffRepository;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StoreStaffAccess {
    private final StoreLocations locations;
    private final StoreStaffRepository staff;
    private final StoreStaffAccountApi accounts;

    DarkStore lockForManagement(UUID storeId, StoreActor actor) {
        if (actor.roles().contains(RoleName.ADMIN.name())) {
            return locations.lock(storeId);
        }
        return requireAssignment(storeId, actor.accountId(), actor.roles(), StaffDesignation.MANAGER);
    }

    // Caller holds the use-case transaction through the protected operation.
    DarkStore requireAssignment(UUID storeId, UUID accountId, Set<String> claims, StaffDesignation required) {
        var store = lockAssignment(storeId, accountId, claims, required);
        requireActiveAccount(accountId);
        return store;
    }

    void requireActiveAccount(UUID accountId) {
        if (!accounts.lockAndCheckActive(accountId)) {
            throw denied();
        }
    }

    DarkStore lockAssignment(UUID storeId, UUID accountId, Set<String> claims, StaffDesignation required) {
        var role = required == StaffDesignation.MANAGER ? RoleName.STORE_MANAGER : RoleName.STORE_STAFF;
        if (!claims.contains(role.name())) {
            throw denied();
        }
        var store = locations.lock(storeId);
        if (store.getStatus() != DarkStoreStatus.ACTIVE) {
            throw denied();
        }
        var assignment = staff.findByStoreIdAndAccountId(storeId, accountId)
                .filter(row -> row.getStatus() == StaffStatus.ACTIVE)
                .orElseThrow(StoreStaffAccess::denied);
        if (assignment.getDesignation() != required) {
            throw denied();
        }
        return store;
    }

    void requireTransferRead(UUID storeId, UUID accountId, Set<String> roles) {
        requireRead(storeId, accountId, roles, StaffDesignation.RECEIVER);
    }

    void requireRead(UUID storeId, UUID accountId, Set<String> roles, StaffDesignation staffRole) {
        if (locations.lock(storeId).getStatus() != DarkStoreStatus.ACTIVE) {
            throw denied();
        }
        var designation = staff.findByStoreIdAndAccountId(storeId, accountId)
                .filter(row -> row.getStatus() == StaffStatus.ACTIVE)
                .orElseThrow(StoreStaffAccess::denied).getDesignation();
        if (designation != StaffDesignation.MANAGER && designation != staffRole) {
            throw denied();
        }
        var role = designation == StaffDesignation.MANAGER ? RoleName.STORE_MANAGER : RoleName.STORE_STAFF;
        if (!roles.contains(role.name())) {
            throw denied();
        }
        requireActiveAccount(accountId);
    }

    private static DarkStoreException denied() {
        return new DarkStoreException(HttpStatus.FORBIDDEN, DarkStoreErrorCode.STAFF_ACCESS_DENIED);
    }
}
