package com.minutemart.quickcommerce.warehouse.internal.enums;

import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import org.springframework.http.HttpStatus;

public enum WarehouseStatus {
    DRAFT, ACTIVE, INACTIVE;

    public void requireTransitionTo(WarehouseStatus target) {
        boolean allowed = switch (this) {
            case DRAFT, INACTIVE -> target == WarehouseStatus.ACTIVE;
            case ACTIVE -> target == WarehouseStatus.INACTIVE;
        };
        if (!allowed) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.WAREHOUSE_TRANSITION_INVALID);
        }
    }
}
