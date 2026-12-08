package com.minutemart.quickcommerce.customer.internal.exception;

import com.minutemart.quickcommerce.customer.internal.enums.CustomerErrorCode;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public class CustomerException extends BusinessException {

    public CustomerException(HttpStatus status, CustomerErrorCode code) {
        super(status, code);
    }

    public static CustomerException customerNotFound() {
        return new CustomerException(HttpStatus.NOT_FOUND, CustomerErrorCode.CUSTOMER_NOT_FOUND);
    }

    public static CustomerException customerInactive() {
        return new CustomerException(HttpStatus.FORBIDDEN, CustomerErrorCode.CUSTOMER_INACTIVE);
    }

    public static CustomerException addressNotFound() {
        return new CustomerException(HttpStatus.NOT_FOUND, CustomerErrorCode.ADDRESS_NOT_FOUND);
    }

    public static CustomerException addressLimitExceeded() {
        return new CustomerException(HttpStatus.CONFLICT, CustomerErrorCode.ADDRESS_LIMIT_EXCEEDED);
    }

    public static CustomerException cannotUnsetDefaultAddress() {
        return new CustomerException(HttpStatus.BAD_REQUEST, CustomerErrorCode.CANNOT_UNSET_DEFAULT_ADDRESS);
    }
}
