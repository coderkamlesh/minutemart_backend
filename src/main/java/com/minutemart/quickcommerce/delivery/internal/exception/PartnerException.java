package com.minutemart.quickcommerce.delivery.internal.exception;

import com.minutemart.quickcommerce.delivery.internal.enums.PartnerErrorCode;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public final class PartnerException extends BusinessException {
    public PartnerException(HttpStatus status, PartnerErrorCode code) {
        super(status, code);
    }
}
