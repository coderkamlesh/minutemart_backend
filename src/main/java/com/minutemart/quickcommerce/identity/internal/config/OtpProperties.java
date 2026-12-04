package com.minutemart.quickcommerce.identity.internal.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("identity.otp")
public record OtpProperties(
        @NotNull Duration ttl,
        @Min(1) int maxAttempts,
        @NotNull Duration resendCooldown,
        @Min(1) int maxRequestsPerHour,
        @NotNull Duration registrationTokenTtl,
        @NotBlank String hmacSecret) {

    @AssertTrue(message = "OTP HMAC secret must be at least 32 bytes")
    public boolean isHmacSecretStrongEnough() {
        return hmacSecret == null || hmacSecret.getBytes(StandardCharsets.UTF_8).length >= 32;
    }

    @AssertTrue(message = "OTP TTL must be at least 30 seconds")
    public boolean isTtlValid() {
        return ttl == null || ttl.compareTo(Duration.ofSeconds(30)) >= 0;
    }

    @AssertTrue(message = "Registration token TTL must be at least 1 minute")
    public boolean isRegistrationTokenTtlValid() {
        return registrationTokenTtl == null || registrationTokenTtl.compareTo(Duration.ofMinutes(1)) >= 0;
    }
}
