package com.minutemart.quickcommerce.storage.internal.exception;

import com.minutemart.quickcommerce.shared.exception.BusinessException;
import com.minutemart.quickcommerce.storage.internal.enums.StorageErrorCode;
import org.springframework.http.HttpStatus;

public class StorageException extends BusinessException {

    public StorageException(HttpStatus status, StorageErrorCode code) {
        super(status, code);
    }

    public StorageException(HttpStatus status, StorageErrorCode code, Throwable cause) {
        super(status, code);
        initCause(cause);
    }

    public static StorageException objectNotFound() {
        return new StorageException(HttpStatus.NOT_FOUND, StorageErrorCode.OBJECT_NOT_FOUND);
    }

    public static StorageException idempotencyConflict() {
        return new StorageException(HttpStatus.CONFLICT, StorageErrorCode.IDEMPOTENCY_CONFLICT);
    }

    public static StorageException invalidObjectState() {
        return new StorageException(HttpStatus.CONFLICT, StorageErrorCode.INVALID_OBJECT_STATE);
    }

    public static StorageException emptyContent() {
        return new StorageException(HttpStatus.BAD_REQUEST, StorageErrorCode.EMPTY_CONTENT);
    }

    public static StorageException payloadTooLarge() {
        return new StorageException(HttpStatus.PAYLOAD_TOO_LARGE, StorageErrorCode.PAYLOAD_TOO_LARGE);
    }

    public static StorageException operationFailed(Throwable cause) {
        return new StorageException(
                HttpStatus.BAD_GATEWAY, StorageErrorCode.STORAGE_OPERATION_FAILED, cause);
    }
}
