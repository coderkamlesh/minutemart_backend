package com.minutemart.quickcommerce.shared.response;

public enum CommonErrorCode implements ErrorCode {
    VALIDATION_ERROR("Request validation failed."),
    PAYLOAD_TOO_LARGE("Request payload is too large."),
    MALFORMED_REQUEST("Malformed JSON request payload."),
    INTERNAL_ERROR("An unexpected error occurred."),
    UNAUTHORIZED("Authentication is required or the access token is invalid."),
    FORBIDDEN("Access is denied.");

    private final String message;

    CommonErrorCode(String message) {
        this.message = message;
    }

    @Override
    public String message() {
        return message;
    }
}
