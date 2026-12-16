package com.minutemart.quickcommerce.payment.internal.exception;

import com.minutemart.quickcommerce.payment.internal.enums.PaymentError;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public final class PaymentException extends BusinessException {
    public PaymentException(PaymentError error) {
        super(error == PaymentError.PAYMENT_INVALID ? HttpStatus.BAD_REQUEST : HttpStatus.CONFLICT, error);
    }
}
