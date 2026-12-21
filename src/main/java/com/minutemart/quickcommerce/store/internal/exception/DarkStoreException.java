package com.minutemart.quickcommerce.store.internal.exception;

import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public final class DarkStoreException extends BusinessException {
    public DarkStoreException(HttpStatus status, DarkStoreErrorCode code) {
        super(status, code);
    }
}
