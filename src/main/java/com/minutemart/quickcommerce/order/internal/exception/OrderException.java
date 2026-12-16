package com.minutemart.quickcommerce.order.internal.exception;

import com.minutemart.quickcommerce.order.internal.enums.OrderError;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public final class OrderException extends BusinessException {
    public OrderException(OrderError error) {
        super(error == OrderError.ORDER_NOT_FOUND ? HttpStatus.NOT_FOUND : HttpStatus.CONFLICT, error);
    }
}
