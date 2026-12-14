package com.minutemart.quickcommerce.seller.internal.exception;

import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public final class SellerException extends BusinessException {
    public SellerException(HttpStatus status, SellerErrorCode code) {
        super(status, code);
    }
}
