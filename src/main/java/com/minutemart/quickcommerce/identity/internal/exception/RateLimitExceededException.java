package com.minutemart.quickcommerce.identity.internal.exception;

import com.minutemart.quickcommerce.identity.internal.enums.IdentityErrorCode;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public class RateLimitExceededException extends BusinessException {

    private final long retryAfterSeconds;

    public RateLimitExceededException(IdentityErrorCode code, long retryAfterSeconds) {
        super(HttpStatus.TOO_MANY_REQUESTS, code);
        this.retryAfterSeconds = Math.max(1L, retryAfterSeconds);
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
