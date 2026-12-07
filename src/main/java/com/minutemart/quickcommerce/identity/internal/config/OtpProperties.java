package com.minutemart.quickcommerce.identity.internal.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("identity.otp")
public record OtpProperties(
        @NotNull Duration ttl,
        @Min(1) int maxAttempts,
        @NotNull Duration resendCooldown,
        @Min(1) int maxRequestsPerHour,
        @Min(1) int maxRequestsPerIpPerHour,
        @NotNull Duration registrationTokenTtl,
        @NotBlank String hmacSecret,
        boolean logOtp,
        Map<String, String> fixedOtps) {

    @ConstructorBinding
    public OtpProperties {
        fixedOtps = fixedOtps == null ? Map.of() : Map.copyOf(fixedOtps);
    }

    public OtpProperties(
            Duration ttl,
            int maxAttempts,
            Duration resendCooldown,
            int maxRequestsPerHour,
            Duration registrationTokenTtl,
            String hmacSecret) {
        this(ttl, maxAttempts, resendCooldown, maxRequestsPerHour, 20, registrationTokenTtl, hmacSecret, false, Map.of());
    }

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

    @AssertTrue(message = "Fixed OTP entries must map a 10-digit Indian mobile number to a 6-digit OTP")
    public boolean areFixedOtpsValid() {
        return fixedOtps.entrySet().stream().allMatch(entry ->
                entry.getKey() != null
                        && entry.getValue() != null
                        && entry.getKey().matches("^[6-9]\\d{9}$")
                        && entry.getValue().matches("^\\d{6}$"));
    }
}
