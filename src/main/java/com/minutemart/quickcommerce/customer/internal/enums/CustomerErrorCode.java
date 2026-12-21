package com.minutemart.quickcommerce.customer.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;

public enum CustomerErrorCode implements ErrorCode {
    CUSTOMER_NOT_FOUND("Customer profile not found."),
    CUSTOMER_INACTIVE("Customer account is not active."),
    ADDRESS_NOT_FOUND("Delivery address not found."),
    ADDRESS_LIMIT_EXCEEDED("Maximum number of saved delivery addresses reached."),
    CANNOT_UNSET_DEFAULT_ADDRESS("Cannot unset the active default address directly. Set another address as default instead.");

    private final String message;

    CustomerErrorCode(String message) {
        this.message = message;
    }

    @Override
    public String message() {
        return message;
    }
}
