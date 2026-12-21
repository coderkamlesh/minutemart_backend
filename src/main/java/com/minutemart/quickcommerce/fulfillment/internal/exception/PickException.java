package com.minutemart.quickcommerce.fulfillment.internal.exception;

import com.minutemart.quickcommerce.fulfillment.internal.enums.PickError;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public final class PickException extends BusinessException {
    public PickException(PickError error) {
        super(switch (error) {
            case PICK_TASK_NOT_FOUND, PACKAGE_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case PACKAGE_CONFLICT, PACKAGE_NOT_READY, PACKAGE_HANDOFF_CONFLICT -> HttpStatus.CONFLICT;
            case PACKAGE_RETURN_CONFLICT, RETURN_STOCK_REJECTED -> HttpStatus.CONFLICT;
            case PICK_NOT_ASSIGNED -> HttpStatus.FORBIDDEN;
            case PICK_TASK_CONFLICT, PICK_SCAN_CONFLICT, PICK_REVIEW_REQUIRED -> HttpStatus.CONFLICT;
            case PICK_PAGE_INVALID -> HttpStatus.BAD_REQUEST;
        }, error);
    }
}
