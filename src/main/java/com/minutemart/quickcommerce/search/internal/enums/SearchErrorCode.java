package com.minutemart.quickcommerce.search.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;

public enum SearchErrorCode implements ErrorCode {
    SEARCH_CUSTOMER_NOT_FOUND("Customer profile not found."),
    SEARCH_ADDRESS_NOT_FOUND("Delivery address not found."),
    SEARCH_INVALID_CURSOR("Search cursor is invalid."),
    SEARCH_INVALID_LIMIT("Page size must be between 1 and 50."),
    SEARCH_INVALID_KEYWORD("Search keyword must be at most 100 characters.");

    private final String message;

    SearchErrorCode(String message) {
        this.message = message;
    }

    @Override
    public String message() {
        return message;
    }
}
