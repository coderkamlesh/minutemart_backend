package com.minutemart.quickcommerce.identity.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Persists failed password attempts outside the rejected login transaction.
 *
 * <p>The login use case throws after recording the failure, so the counter update needs its own
 * transaction and must commit even though the caller's transaction rolls back.</p>
 */
@Service
public class LoginFailureApplicationService {

    private final IdentityAccountRepository identityAccounts;
    private final IdentityAuthProperties properties;
    private final IdentityClock clock;

    public LoginFailureApplicationService(
            IdentityAccountRepository identityAccounts,
            IdentityAuthProperties properties,
            IdentityClock clock
    ) {
        this.identityAccounts = identityAccounts;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(UUID identityId) {
        int maxAttempts = Math.max(1, properties.getLoginMaxAttempts());
        Instant lockedUntil = clock.now().plus(properties.getLoginLockDuration());
        identityAccounts.recordFailedLogin(identityId, maxAttempts, lockedUntil);
    }
}
