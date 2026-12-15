package com.minutemart.quickcommerce.serviceability.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum ServiceabilityErrorCode implements ErrorCode {
    COVERAGE_NOT_FOUND("Coverage mapping not found."),
    COVERAGE_INVALID("Coverage country, postal code, priority or store is invalid."),
    COVERAGE_STORE_NOT_FOUND("Store not found."),
    COVERAGE_DUPLICATE("Coverage mapping already exists for this country, postal code and store."),
    COVERAGE_VERSION_CONFLICT("Coverage mapping has changed. Reload before saving."),
    COVERAGE_STATE_CONFLICT("Coverage mapping is already in the requested state."),
    COVERAGE_PAGE_INVALID("Invalid page or page size. Size must be between 1 and 100.");

    private final String message;

    @Override
    public String message() {
        return message;
    }
}
