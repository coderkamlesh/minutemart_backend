package com.minutemart.quickcommerce.storage.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;

public enum StorageErrorCode implements ErrorCode {
    OBJECT_NOT_FOUND("Stored object not found."),
    IDEMPOTENCY_CONFLICT("A different request already used this idempotency key."),
    INVALID_OBJECT_STATE("Stored object is not in a state that allows this operation."),
    EMPTY_CONTENT("Uploaded content must not be empty."),
    PAYLOAD_TOO_LARGE("Uploaded content exceeds the maximum allowed size."),
    STORAGE_OPERATION_FAILED("Object storage operation failed.");

    private final String message;

    StorageErrorCode(String message) {
        this.message = message;
    }

    @Override
    public String message() {
        return message;
    }
}
