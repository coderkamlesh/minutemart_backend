package com.minutemart.quickcommerce.shared.exception;

import com.minutemart.quickcommerce.shared.response.ErrorCode;
import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends BusinessException {

    public ResourceNotFoundException(ErrorCode code) {
        super(HttpStatus.NOT_FOUND, code);
    }
}
