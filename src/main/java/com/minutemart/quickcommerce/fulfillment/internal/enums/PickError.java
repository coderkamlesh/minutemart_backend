package com.minutemart.quickcommerce.fulfillment.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum PickError implements ErrorCode {
    PICK_TASK_NOT_FOUND("Pick task not found."),
    PICK_TASK_CONFLICT("Pick task already assigned or under review."),
    PICK_NOT_ASSIGNED("Only the assigned keeper may handle this task."),
    PICK_SCAN_CONFLICT("Scan details, operation identity or quantity conflict with the allocation."),
    PICK_REVIEW_REQUIRED("Picking stopped. Review the task and reserved stock."),
    PACKAGE_HANDOFF_CONFLICT("Package label, pickup authorization or custody conflicts with this transfer."),
    PACKAGE_NOT_FOUND("Package not found."),
    PACKAGE_CONFLICT("Package label, operation or task already used."),
    PACKAGE_NOT_READY("Packing requires a removed task with complete scan totals."),
    PACKAGE_RETURN_CONFLICT("Return receipt or inspection conflicts with the saved state."),
    RETURN_STOCK_REJECTED("Returned packs cannot be restocked into the selected bin."),
    PICK_PAGE_INVALID("Page must be nonnegative.");

    private final String message;

    @Override
    public String message() {
        return message;
    }
}
