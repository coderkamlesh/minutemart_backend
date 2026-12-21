package com.minutemart.quickcommerce.delivery.internal.exception;

import com.minutemart.quickcommerce.delivery.internal.enums.AssignmentErrorCode;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public final class AssignmentException extends BusinessException {
    public AssignmentException(HttpStatus status, AssignmentErrorCode code) {
        super(status, code);
    }
}
