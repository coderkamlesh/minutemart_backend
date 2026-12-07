package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.internal.config.SmsGatewayProperties;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@ConditionalOnProperty(prefix = "identity.otp", name = "sender", havingValue = "live")
public final class LiveSmsOtpSender implements OtpSender {

    private final RestClient restClient;
    private final SmsGatewayProperties properties;

    public LiveSmsOtpSender(SmsGatewayProperties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.connectTimeout());
        requestFactory.setReadTimeout(properties.readTimeout());
        this.restClient = RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.apiKey())
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    @Override
    public void send(String mobileNumber, String code) {
        if (mobileNumber == null || mobileNumber.isBlank()) {
            throw new IllegalArgumentException("OTP mobile number is required.");
        }
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("OTP code is required.");
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("mobileNumber", mobileNumber);
        payload.put("otp", code);
        payload.put("senderId", properties.senderId());
        if (properties.templateId() != null && !properties.templateId().isBlank()) {
            payload.put("templateId", properties.templateId());
        }

        restClient.post()
                .body(payload)
                .retrieve()
                .toBodilessEntity();
    }
}
