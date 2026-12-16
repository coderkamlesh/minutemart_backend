package com.minutemart.quickcommerce.delivery.internal.exception;

import com.minutemart.quickcommerce.delivery.internal.enums.ReturnErrorCode;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public final class ReturnException extends BusinessException {
    public ReturnException(HttpStatus status, ReturnErrorCode code) {
        super(status, code);
    }
}
