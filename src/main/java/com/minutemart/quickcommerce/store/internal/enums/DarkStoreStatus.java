package com.minutemart.quickcommerce.store.internal.enums;

import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import org.springframework.http.HttpStatus;

public enum DarkStoreStatus {
    DRAFT, ACTIVE, INACTIVE;

    public void requireTransitionTo(DarkStoreStatus target) {
        boolean allowed = switch (this) {
            case DRAFT, INACTIVE -> target == DarkStoreStatus.ACTIVE;
            case ACTIVE -> target == DarkStoreStatus.INACTIVE;
        };
        if (!allowed) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.STORE_TRANSITION_INVALID);
        }
    }
}
