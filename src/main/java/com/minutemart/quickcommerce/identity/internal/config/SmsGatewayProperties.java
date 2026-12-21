package com.minutemart.quickcommerce.identity.internal.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConditionalOnProperty(prefix = "identity.otp", name = "sender", havingValue = "live")
@ConfigurationProperties("identity.otp.sms")
public record SmsGatewayProperties(
        @NotBlank String baseUrl,
        @NotBlank String apiKey,
        @NotBlank String senderId,
        String templateId,
        @NotNull Duration connectTimeout,
        @NotNull Duration readTimeout) {

    @AssertTrue(message = "SMS gateway base URL must use http or https")
    public boolean isBaseUrlValid() {
        return baseUrl == null || baseUrl.startsWith("http://") || baseUrl.startsWith("https://");
    }

    @AssertTrue(message = "SMS gateway connect timeout must be at least 1 second")
    public boolean isConnectTimeoutValid() {
        return connectTimeout == null || connectTimeout.compareTo(Duration.ofSeconds(1)) >= 0;
    }

    @AssertTrue(message = "SMS gateway read timeout must be at least 1 second")
    public boolean isReadTimeoutValid() {
        return readTimeout == null || readTimeout.compareTo(Duration.ofSeconds(1)) >= 0;
    }
}
