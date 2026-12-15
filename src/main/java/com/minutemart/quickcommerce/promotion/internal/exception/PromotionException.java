package com.minutemart.quickcommerce.promotion.internal.exception;

import com.minutemart.quickcommerce.promotion.internal.enums.PromotionErrorCode;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public final class PromotionException extends BusinessException {
    public PromotionException(HttpStatus status, PromotionErrorCode code) {
        super(status, code);
    }
}
