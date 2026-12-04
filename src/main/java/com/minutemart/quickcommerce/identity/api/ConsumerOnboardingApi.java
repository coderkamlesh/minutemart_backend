package com.minutemart.quickcommerce.identity.api;

public interface ConsumerOnboardingApi {

    PendingRegistrationInfo validateRegistrationToken(String rawRegistrationToken);

    IssuedSessionResult finalizeConsumerRegistration(String rawRegistrationToken, String deviceId, String ipAddress);
}
