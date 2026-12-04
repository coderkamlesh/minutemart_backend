package com.minutemart.quickcommerce.identity.internal.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("identity.security")
public record SecurityProperties(
        @NotEmpty List<@NotBlank String> allowedOrigins,
        @NotNull @Valid RefreshCookie refreshCookie,
        @NotNull @Valid CsrfCookie csrfCookie) {

    @AssertTrue(message = "Allowed origins must be explicit HTTP(S) origins without paths, credentials, or wildcards")
    public boolean isAllowedOriginsValid() {
        if (allowedOrigins == null) {
            return true;
        }
        return allowedOrigins.stream().allMatch(SecurityProperties::isOrigin);
    }

    @AssertTrue(message = "Refresh and CSRF cookies must use different names")
    public boolean isCookieNamesDistinct() {
        return refreshCookie == null || csrfCookie == null
                || !java.util.Objects.equals(refreshCookie.name(), csrfCookie.name());
    }

    private static boolean isOrigin(String value) {
        if (value == null || value.contains("*")) {
            return false;
        }
        try {
            URI uri = URI.create(value);
            return ("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
                    && uri.getHost() != null && uri.getRawUserInfo() == null
                    && (uri.getRawPath() == null || uri.getRawPath().isEmpty())
                    && uri.getRawQuery() == null && uri.getRawFragment() == null
                    && (uri.getPort() == -1 || uri.getPort() > 0 && uri.getPort() <= 65535);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    public record RefreshCookie(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]+") String name,
            @NotBlank @Pattern(regexp = "/[A-Za-z0-9/_-]*") String path,
            @NotNull Boolean httpOnly,
            @NotNull Boolean secure,
            @NotBlank @Pattern(regexp = "Strict|Lax|None") String sameSite,
            @NotNull Duration maxAge) {

        @AssertTrue(message = "Refresh cookie must be HttpOnly")
        public boolean isHttpOnlyEnabled() {
            return Boolean.TRUE.equals(httpOnly);
        }

        @AssertTrue(message = "Refresh cookie max-age must be at least one second")
        public boolean isMaxAgeValid() {
            return maxAge == null || maxAge.compareTo(Duration.ofSeconds(1)) >= 0;
        }

        @AssertTrue(message = "SameSite=None requires a Secure refresh cookie")
        public boolean isSameSiteSecure() {
            return !"None".equals(sameSite) || Boolean.TRUE.equals(secure);
        }
    }

    public record CsrfCookie(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]+") String name,
            @NotBlank @Pattern(regexp = "/[A-Za-z0-9/_-]*") String path,
            @NotNull Boolean httpOnly,
            @NotNull Boolean secure,
            @NotBlank @Pattern(regexp = "Strict|Lax|None") String sameSite) {

        @AssertTrue(message = "SameSite=None requires a Secure CSRF cookie")
        public boolean isSameSiteSecure() {
            return !"None".equals(sameSite) || Boolean.TRUE.equals(secure);
        }
    }
}
