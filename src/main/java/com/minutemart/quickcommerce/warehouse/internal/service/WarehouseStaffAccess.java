package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.identity.api.WarehouseStaffAccountApi;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReceivingActor;
import com.minutemart.quickcommerce.warehouse.internal.enums.StaffDesignation;
import com.minutemart.quickcommerce.warehouse.internal.enums.StaffStatus;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseStatus;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.WarehouseStaffRepository;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class WarehouseStaffAccess {
    private final StorageLocations locations;
    private final WarehouseStaffRepository staff;
    private final WarehouseStaffAccountApi accounts;

    void requireReceivingRead(UUID warehouseId, ReceivingActor actor) {
        requireRead(warehouseId, actor, false);
    }

    void requireStockRead(UUID site, ReceivingActor actor) {
        var designation = activeDesignation(site, actor.accountId());
        if (designation == StaffDesignation.MANAGER && actor.roles().contains(RoleName.WAREHOUSE_MANAGER.name())) {
            return;
        }
        if (designation != StaffDesignation.STORE_KEEPER || !actor.roles().contains(RoleName.WAREHOUSE_STAFF.name())) {
            throw denied();
        }
    }

    void requirePutawayRead(UUID warehouseId, ReceivingActor actor) {
        requireRead(warehouseId, actor, true);
    }

    private void requireRead(UUID warehouseId, ReceivingActor actor, boolean putaway) {
        if (actor.roles().contains(RoleName.ADMIN.name())) {
            locations.find(warehouseId);
            return;
        }
        if (!actor.roles().contains(RoleName.WAREHOUSE_MANAGER.name())
                && !actor.roles().contains(RoleName.WAREHOUSE_STAFF.name())) {
            throw denied();
        }
        var designation = activeDesignation(warehouseId, actor.accountId());
        boolean allowed = switch (designation) {
            case MANAGER -> actor.roles().contains(RoleName.WAREHOUSE_MANAGER.name());
            case STORE_KEEPER -> putaway && actor.roles().contains(RoleName.WAREHOUSE_STAFF.name());
            case RECEIVER, QUALITY_INSPECTOR -> !putaway && actor.roles().contains(RoleName.WAREHOUSE_STAFF.name());
            default -> false;
        };
        if (!allowed) {
            throw denied();
        }
    }

    void requireReturnRead(UUID warehouseId, ReceivingActor actor) {
        if (actor.roles().contains(RoleName.ADMIN.name())) {
            locations.find(warehouseId);
            return;
        }
        if (!actor.roles().contains(RoleName.WAREHOUSE_MANAGER.name())
                && !actor.roles().contains(RoleName.WAREHOUSE_STAFF.name())) {
            throw denied();
        }
        var designation = activeDesignation(warehouseId, actor.accountId());
        boolean allowed = switch (designation) {
            case MANAGER -> actor.roles().contains(RoleName.WAREHOUSE_MANAGER.name());
            case DISPATCHER, QUALITY_INSPECTOR -> actor.roles().contains(RoleName.WAREHOUSE_STAFF.name());
            default -> false;
        };
        if (!allowed) {
            throw denied();
        }
    }

    void requireManager(UUID warehouseId, ReceivingActor actor) {
        if (!actor.roles().contains(RoleName.WAREHOUSE_MANAGER.name())) {
            throw denied();
        }
        requireAssignment(warehouseId, actor.accountId(), StaffDesignation.MANAGER);
    }

    void requireDispatchRead(UUID warehouseId, ReceivingActor actor) {
        var designation = activeDesignation(warehouseId, actor.accountId());
        boolean allowed = switch (designation) {
            case MANAGER -> actor.roles().contains(RoleName.WAREHOUSE_MANAGER.name());
            case DISPATCHER -> actor.roles().contains(RoleName.WAREHOUSE_STAFF.name());
            default -> false;
        };
        if (!allowed) {
            throw denied();
        }
    }

    void requireDispatcher(UUID warehouseId, ReceivingActor actor) {
        if (!actor.roles().contains(RoleName.WAREHOUSE_STAFF.name())) {
            throw denied();
        }
        requireAssignment(warehouseId, actor.accountId(), StaffDesignation.DISPATCHER);
    }

    void requireCreditAdmin(UUID warehouseId, ReceivingActor actor) {
        if (!actor.roles().contains(RoleName.ADMIN.name())) {
            throw denied();
        }
        locations.lock(warehouseId);
        if (!accounts.lockAndCheckActive(actor.accountId())) {
            throw denied();
        }
    }

    void requireReceiver(UUID warehouseId, ReceivingActor actor) {
        if (!actor.roles().contains(RoleName.WAREHOUSE_STAFF.name())) {
            throw denied();
        }
        requireAssignment(warehouseId, actor.accountId(), StaffDesignation.RECEIVER);
    }

    void requireInspector(UUID warehouseId, ReceivingActor actor) {
        if (!actor.roles().contains(RoleName.WAREHOUSE_STAFF.name())) {
            throw denied();
        }
        requireAssignment(warehouseId, actor.accountId(), StaffDesignation.QUALITY_INSPECTOR);
    }

    void requireStoreKeeper(UUID warehouseId, ReceivingActor actor) {
        if (!actor.roles().contains(RoleName.WAREHOUSE_STAFF.name())) {
            throw denied();
        }
        requireAssignment(warehouseId, actor.accountId(), StaffDesignation.STORE_KEEPER);
    }

    void requireAssignment(UUID warehouseId, UUID accountId, StaffDesignation required) {
        if (activeDesignation(warehouseId, accountId) != required) {
            throw denied();
        }
    }

    private StaffDesignation activeDesignation(UUID warehouseId, UUID accountId) {
        if (locations.lock(warehouseId).getStatus() != WarehouseStatus.ACTIVE) {
            throw denied();
        }
        var assignment = staff.findByWarehouseIdAndAccountId(warehouseId, accountId)
                .filter(row -> row.getStatus() == StaffStatus.ACTIVE)
                .orElseThrow(WarehouseStaffAccess::denied);
        if (!accounts.lockAndCheckActive(accountId)) {
            throw denied();
        }
        return assignment.getDesignation();
    }

    private static WarehouseException denied() {
        return new WarehouseException(HttpStatus.FORBIDDEN, WarehouseErrorCode.STAFF_ACCESS_DENIED);
    }
}
