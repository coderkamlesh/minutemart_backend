package com.minutemart.quickcommerce.delivery.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum PickupErrorCode implements ErrorCode {
    PICKUP_DENIED("Pickup access denied."),
    PICKUP_ASSIGNMENT_NOT_FOUND("No current assignment in this scope."),
    PICKUP_PROOF_INVALID("Pickup proof is invalid or expired."),
    PICKUP_UNAVAILABLE("This package is no longer available for pickup.");

    private final String message;

    @Override
    public String message() {
        return message;
    }
}
