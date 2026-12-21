package com.minutemart.quickcommerce.delivery.internal.exception;

import com.minutemart.quickcommerce.delivery.internal.enums.TripErrorCode;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public final class TripException extends BusinessException {
    public TripException(HttpStatus status, TripErrorCode code) {
        super(status, code);
    }
}
