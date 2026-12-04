package com.minutemart.quickcommerce.identity.internal.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("identity.jwt")
public record JwtProperties(
        @NotBlank String issuer,
        @NotBlank String audience,
        @NotBlank String secret,
        @NotNull Duration accessTokenTtl) {

    @AssertTrue(message = "JWT secret must be at least 32 bytes for HS256")
    public boolean isSecretStrongEnough() {
        return secret == null || secret.getBytes(StandardCharsets.UTF_8).length >= 32;
    }

    @AssertTrue(message = "Access token TTL must be at least 1 minute")
    public boolean isAccessTokenTtlValid() {
        return accessTokenTtl == null || accessTokenTtl.compareTo(Duration.ofMinutes(1)) >= 0;
    }
}
