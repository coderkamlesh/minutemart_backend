package com.minutemart.quickcommerce.pricing.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum PricingErrorCode implements ErrorCode {
    PRICE_NOT_FOUND("Price schedule not found."),
    PRICE_INVALID("Price amount and effective interval are invalid."),
    PRICE_STORE_NOT_FOUND("Store not found."),
    PRICE_SKU_NOT_FOUND("Catalog SKU not found."),
    PRICE_OVERLAP("Price interval overlaps an existing schedule for this store and SKU."),
    PRICE_VERSION_CONFLICT("Price schedule has changed. Reload before saving."),
    PRICE_END_CONFLICT("Price schedule is already ended or the requested end does not shorten it."),
    PRICE_PAGE_INVALID("Invalid page or page size. Size must be between 1 and 100.");

    private final String message;

    @Override
    public String message() {
        return message;
    }
}
