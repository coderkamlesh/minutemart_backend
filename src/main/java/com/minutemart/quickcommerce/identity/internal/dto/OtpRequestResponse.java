package com.minutemart.quickcommerce.identity.internal.dto;

import java.time.Instant;
import java.util.UUID;

public record OtpRequestResponse(
        UUID challengeId,
        Instant expiresAt,
        long retryAfterSeconds) {
}
