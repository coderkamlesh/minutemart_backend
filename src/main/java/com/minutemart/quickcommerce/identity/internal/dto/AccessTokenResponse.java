package com.minutemart.quickcommerce.identity.internal.dto;

import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import java.util.UUID;

public record AccessTokenResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        UUID accountId) {

    public static AccessTokenResponse from(IssuedSessionResult session) {
        return new AccessTokenResponse(
                session.accessToken(),
                "Bearer",
                session.expiresInSeconds(),
                session.accountId());
    }
}
