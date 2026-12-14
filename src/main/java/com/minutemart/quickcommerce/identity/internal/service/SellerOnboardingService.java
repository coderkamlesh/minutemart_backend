package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import com.minutemart.quickcommerce.identity.api.SellerOnboardingApi;
import com.minutemart.quickcommerce.identity.internal.entity.Account;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellerOnboardingService implements SellerOnboardingApi {
    private final RegistrationCredentials credentials;
    private final AccountRoleService roles;
    private final SessionIssuanceService sessions;

    @Override
    @Transactional
    public IssuedSessionResult startApplicantSession(String registrationToken, String deviceId, String ipAddress) {
        Account account = credentials.consume(registrationToken);
        return sessions.issueNewSession(account, roles.findRoles(account.getId()), deviceId, ipAddress, Instant.now());
    }
}
