package com.minutemart.quickcommerce.inventory.internal.exception;

import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public final class TransferException extends BusinessException {
    public TransferException(TransferError error) {
        super(switch (error) {
            case STOCK_REVIEW -> HttpStatus.FORBIDDEN;
            case STOCK_INVALID -> HttpStatus.BAD_REQUEST;
            case TRANSFER_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case TRANSFER_PAGE_INVALID, TRANSFER_INVALID_LINES, TRANSFER_INVALID_QUANTITY, TRANSFER_REASON -> HttpStatus.BAD_REQUEST;
            default -> HttpStatus.CONFLICT;
        }, error);
    }
}
