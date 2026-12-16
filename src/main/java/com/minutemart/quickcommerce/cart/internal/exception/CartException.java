package com.minutemart.quickcommerce.cart.internal.exception;

import com.minutemart.quickcommerce.cart.internal.enums.CartErrorCode;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public final class CartException extends BusinessException {
    public CartException(HttpStatus status, CartErrorCode code) {
        super(status, code);
    }
}
