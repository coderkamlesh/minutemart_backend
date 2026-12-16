package com.minutemart.quickcommerce.delivery.internal.exception;

import com.minutemart.quickcommerce.delivery.internal.enums.PickupErrorCode;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public final class PickupException extends BusinessException {
    public PickupException(HttpStatus status, PickupErrorCode code) {
        super(status, code);
    }
}
