package com.minutemart.quickcommerce.identity.api;

/** Exchanges a first-login OTP registration token without granting seller approval. */
public interface SellerOnboardingApi {
    IssuedSessionResult startApplicantSession(String registrationToken, String deviceId, String ipAddress);
}
