package com.minutemart.quickcommerce.identity.internal.web;

import com.minutemart.quickcommerce.identity.internal.config.SecurityProperties;
import java.time.Duration;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class RefreshCookieFactory {

    private final SecurityProperties.RefreshCookie settings;

    public RefreshCookieFactory(SecurityProperties properties) {
        this.settings = properties.refreshCookie();
    }

    public ResponseCookie create(String token, Duration remainingSessionLifetime) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Refresh token is required.");
        }
        if (remainingSessionLifetime == null
                || remainingSessionLifetime.compareTo(Duration.ofSeconds(1)) < 0) {
            throw new IllegalArgumentException("Remaining session lifetime must be at least one second.");
        }
        Duration maxAge = remainingSessionLifetime.compareTo(settings.maxAge()) < 0
                ? remainingSessionLifetime : settings.maxAge();
        return cookie(token, maxAge);
    }

    public ResponseCookie clear() {
        return cookie("", Duration.ZERO);
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(settings.name(), value)
                .path(settings.path())
                .httpOnly(settings.httpOnly())
                .secure(settings.secure())
                .sameSite(settings.sameSite())
                .maxAge(maxAge)
                .build();
    }
}
