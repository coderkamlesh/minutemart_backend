package com.minutemart.quickcommerce.delivery.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum ReturnErrorCode implements ErrorCode {
    RETURN_DENIED("Return access denied."),
    RETURN_NOT_FOUND("No returnable assignment in this scope."),
    RETURN_PROOF_INVALID("Return proof is invalid or expired."),
    RETURN_STATE_CONFLICT("Return is not pending for this package.");

    private final String message;

    @Override
    public String message() {
        return message;
    }
}
