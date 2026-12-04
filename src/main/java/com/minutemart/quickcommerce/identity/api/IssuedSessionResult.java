package com.minutemart.quickcommerce.identity.api;

import java.util.UUID;

public record IssuedSessionResult(
        UUID accountId,
        String accessToken,
        long expiresInSeconds,
        String refreshCookieHeader) {
}
