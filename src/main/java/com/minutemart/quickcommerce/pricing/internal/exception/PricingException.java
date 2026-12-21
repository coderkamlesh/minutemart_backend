package com.minutemart.quickcommerce.pricing.internal.exception;

import com.minutemart.quickcommerce.pricing.internal.enums.PricingErrorCode;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public final class PricingException extends BusinessException {
    public PricingException(HttpStatus status, PricingErrorCode code) {
        super(status, code);
    }
}
