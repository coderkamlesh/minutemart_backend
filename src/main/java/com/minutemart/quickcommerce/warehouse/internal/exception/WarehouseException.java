package com.minutemart.quickcommerce.warehouse.internal.exception;

import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public final class WarehouseException extends BusinessException {
    public WarehouseException(HttpStatus status, WarehouseErrorCode code) {
        super(status, code);
    }
}
