package com.minutemart.quickcommerce.delivery.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum PartnerErrorCode implements ErrorCode {
    PARTNER_ADMIN_REQUIRED("Administrator access required."),
    PARTNER_STORE_NOT_FOUND("Store not found."),
    PARTNER_ACCOUNT_INELIGIBLE("An active account is required."),
    PARTNER_STORE_CONFLICT("Account already assigned to another store."),
    PARTNER_NOT_FOUND("Delivery partner not found."),
    PARTNER_VERSION_CONFLICT("Delivery partner version is outdated."),
    PARTNER_PAGE_INVALID("Invalid page or size. Size must be between 1 and 100.");

    private final String message;

    @Override
    public String message() {
        return message;
    }
}
