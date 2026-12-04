package com.minutemart.quickcommerce.identity.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;

public enum IdentityErrorCode implements ErrorCode {
    INVALID_OTP("Invalid or expired OTP."),
    INVALID_REFRESH_TOKEN("Authentication session is invalid or expired."),
    INVALID_REGISTRATION_TOKEN("Registration token is invalid or expired."),
    ACCOUNT_UNAVAILABLE("Account is not eligible for authentication."),
    OTP_DELIVERY_FAILED("Unable to deliver OTP right now. Please try again."),
    OTP_COOLDOWN_ACTIVE("Please wait before requesting another OTP."),
    OTP_RATE_LIMIT_EXCEEDED("Too many OTP requests. Please try again later."),
    INVALID_PHONE_NUMBER("Please provide a valid Indian mobile number.");

    private final String message;

    IdentityErrorCode(String message) {
        this.message = message;
    }

    @Override
    public String message() {
        return message;
    }
}
