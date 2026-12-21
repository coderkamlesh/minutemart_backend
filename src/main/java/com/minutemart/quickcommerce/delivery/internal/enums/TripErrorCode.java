package com.minutemart.quickcommerce.delivery.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum TripErrorCode implements ErrorCode {
    TRIP_DENIED("Delivery access denied."),
    TRIP_NOT_FOUND("No picked-up delivery in this scope."),
    TRIP_STATE_CONFLICT("This transition is not available for the current delivery status."),
    TRIP_OPERATION_CONFLICT("Operation ID already used for another request."),
    TRIP_PROOF_INVALID("Delivery proof is invalid or expired.");

    private final String message;

    @Override
    public String message() {
        return message;
    }
}
