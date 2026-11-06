package com.minutemart.quickcommerce.identity.application;

import com.minutemart.quickcommerce.identity.api.IdentityApiException;
import com.minutemart.quickcommerce.identity.domain.IdentityException;

import java.util.function.Supplier;

/**
 * Translates module-internal identity failures at the public contract boundary.
 *
 * <p>Consumers of an identity API must receive a stable {@link IdentityApiException} code rather
 * than a domain exception, aggregate, or repository type (ADR-0003).</p>
 */
final class IdentityApiFailures {

    private IdentityApiFailures() {
    }

    static <T> T translate(Supplier<T> action) {
        try {
            return action.get();
        } catch (IdentityException exception) {
            throw new IdentityApiException(exception.error().name());
        }
    }

    static void translate(Runnable action) {
        try {
            action.run();
        } catch (IdentityException exception) {
            throw new IdentityApiException(exception.error().name());
        }
    }
}
