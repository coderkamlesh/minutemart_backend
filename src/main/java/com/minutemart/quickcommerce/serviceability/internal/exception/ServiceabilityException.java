package com.minutemart.quickcommerce.serviceability.internal.exception;

import com.minutemart.quickcommerce.serviceability.internal.enums.ServiceabilityErrorCode;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public final class ServiceabilityException extends BusinessException {
    public ServiceabilityException(HttpStatus status, ServiceabilityErrorCode code) {
        super(status, code);
    }
}
