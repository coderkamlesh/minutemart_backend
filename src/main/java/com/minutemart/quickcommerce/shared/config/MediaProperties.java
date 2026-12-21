package com.minutemart.quickcommerce.shared.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("media")
public record MediaProperties(@NotNull @Valid Cdn cdn, @NotNull @Valid Cache cache) {

    public record Cdn(@NotNull Boolean enabled, URI baseUrl) {
        @AssertTrue(message = "Enabled CDN requires an HTTPS origin without credentials, path, query or fragment")
        public boolean isOriginValid() {
            return !Boolean.TRUE.equals(enabled) || (baseUrl != null
                    && "https".equalsIgnoreCase(baseUrl.getScheme())
                    && baseUrl.getHost() != null
                    && baseUrl.getPort() != 0 && baseUrl.getPort() <= 65535
                    && baseUrl.getRawUserInfo() == null
                    && baseUrl.getRawQuery() == null && baseUrl.getRawFragment() == null
                    && (baseUrl.getRawPath().isEmpty() || baseUrl.getRawPath().equals("/")));
        }
    }

    public record Cache(@NotNull Duration browserTtl, @NotNull Duration sharedTtl) {
        @AssertTrue(message = "Media cache durations must be non-negative whole seconds")
        public boolean isDurationValid() {
            return valid(browserTtl) && valid(sharedTtl);
        }

        private static boolean valid(Duration ttl) {
            return ttl != null && !ttl.isNegative() && ttl.getNano() == 0;
        }
    }
}
