package com.minutemart.quickcommerce.identity.api;

import java.util.Objects;

/**
 * Identity contract failure that is safe to cross the module boundary.
 *
 * <p>The {@link #code()} value is a stable, machine-readable identity error code. Callers must not
 * depend on domain exception types or on the exception message.</p>
 */
public final class IdentityApiException extends RuntimeException {

    private final String code;

    public IdentityApiException(String code) {
        super(Objects.requireNonNull(code, "code must not be null"));
        this.code = code;
    }

    public String code() {
        return code;
    }
}
