package com.minutemart.quickcommerce.delivery.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum AssignmentErrorCode implements ErrorCode {
    ASSIGNMENT_ADMIN_REQUIRED("Administrator access required."),
    ASSIGNMENT_PACKAGE_NOT_FOUND("Package intake not found in this store."),
    ASSIGNMENT_NOT_FOUND("No current assignment for this package in this store."),
    ASSIGNMENT_PACKAGE_UNAVAILABLE("Package is no longer ready for assignment."),
    ASSIGNMENT_PARTNER_INELIGIBLE("An active delivery partner from this store is required."),
    ASSIGNMENT_VERSION_CONFLICT("Check the current assignment version before assigning."),
    ASSIGNMENT_OPERATION_CONFLICT("Operation ID was already used for another request."),
    ASSIGNMENT_PARTNER_UNCHANGED("Choose a different partner for reassignment.");

    private final String message;

    @Override
    public String message() {
        return message;
    }
}
