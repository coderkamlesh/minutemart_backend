package com.minutemart.quickcommerce.identity.internal.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record OtpVerifyResponse(
        String status,
        String accessToken,
        String tokenType,
        Long expiresInSeconds,
        UUID accountId,
        String registrationToken,
        Instant registrationTokenExpiresAt) {

    public static OtpVerifyResponse authenticated(IssuedSessionResult session) {
        return new OtpVerifyResponse(
                "AUTHENTICATED",
                session.accessToken(),
                "Bearer",
                session.expiresInSeconds(),
                session.accountId(),
                null,
                null);
    }

    public static OtpVerifyResponse registrationRequired(String registrationToken, Instant expiresAt) {
        return new OtpVerifyResponse(
                "REGISTRATION_REQUIRED",
                null,
                null,
                null,
                null,
                registrationToken,
                expiresAt);
    }
}
