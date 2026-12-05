package com.minutemart.quickcommerce.identity.internal.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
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
        return OtpVerifyResponse.builder()
                .status("AUTHENTICATED")
                .accessToken(session.accessToken())
                .tokenType("Bearer")
                .expiresInSeconds(session.expiresInSeconds())
                .accountId(session.accountId())
                .build();
    }

    public static OtpVerifyResponse registrationRequired(String registrationToken, Instant expiresAt) {
        return OtpVerifyResponse.builder()
                .status("REGISTRATION_REQUIRED")
                .registrationToken(registrationToken)
                .registrationTokenExpiresAt(expiresAt)
                .build();
    }
}
