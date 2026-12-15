package com.minutemart.quickcommerce.promotion.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum PromotionErrorCode implements ErrorCode {
    PROMOTION_NOT_FOUND("Promotion not found."),
    PROMOTION_INVALID("Promotion rule, name and effective interval are invalid."),
    PROMOTION_STORE_NOT_FOUND("Store not found."),
    PROMOTION_SKU_NOT_FOUND("Catalog SKU not found."),
    PROMOTION_VERSION_CONFLICT("Promotion has changed. Reload before saving."),
    PROMOTION_STATE_CONFLICT("Promotion is disabled and cannot be changed."),
    PROMOTION_END_CONFLICT("Promotion has already ended or the requested end does not shorten it."),
    PROMOTION_PAGE_INVALID("Invalid page or page size. Size must be between 1 and 100."),
    PROMOTION_EVALUATION_INVALID("Promotion evaluation request is invalid."),
    PROMOTION_CURRENCY_MISMATCH("Only INR prices are supported for promotion evaluation.");

    private final String message;

    @Override
    public String message() {
        return message;
    }
}
