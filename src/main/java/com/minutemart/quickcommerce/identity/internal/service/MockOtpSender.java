package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.internal.config.OtpProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@ConditionalOnProperty(prefix = "identity.otp", name = "sender", havingValue = "mock")
public final class MockOtpSender implements OtpSender {

    private final boolean logOtp;

    public MockOtpSender(OtpProperties otpProperties) {
        this.logOtp = otpProperties.logOtp();
        log.warn("Mock OTP sender is active. No SMS messages will be delivered.");
    }

    @Override
    public void send(String mobileNumber, String code) {
        if (mobileNumber == null || mobileNumber.isBlank()) {
            throw new IllegalArgumentException("OTP mobile number is required.");
        }
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("OTP code is required.");
        }
        if (logOtp) {
            log.info("[MOCK OTP] mobileNumber={} otp={}", mobileNumber, code);
        }
    }
}
