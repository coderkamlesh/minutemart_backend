package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.api.ConsumerOnboardingApi;
import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import com.minutemart.quickcommerce.identity.api.PendingRegistrationInfo;
import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.identity.events.ConsumerRegistrationCompletedEvent;
import com.minutemart.quickcommerce.identity.internal.entity.Account;
import com.minutemart.quickcommerce.identity.internal.entity.AccountRole;
import com.minutemart.quickcommerce.identity.internal.entity.RegistrationToken;
import com.minutemart.quickcommerce.identity.internal.exception.IdentityException;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRepository;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRoleRepository;
import com.minutemart.quickcommerce.identity.internal.repository.RegistrationTokenRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConsumerOnboardingService implements ConsumerOnboardingApi {

    private final RegistrationTokenRepository registrationTokenRepository;
    private final AccountRepository accountRepository;
    private final AccountRoleRepository accountRoleRepository;
    private final TokenCryptoService tokenCryptoService;
    private final SessionIssuanceService sessionIssuanceService;
    private final ApplicationEventPublisher eventPublisher;

    public ConsumerOnboardingService(
            RegistrationTokenRepository registrationTokenRepository,
            AccountRepository accountRepository,
            AccountRoleRepository accountRoleRepository,
            TokenCryptoService tokenCryptoService,
            SessionIssuanceService sessionIssuanceService,
            ApplicationEventPublisher eventPublisher) {
        this.registrationTokenRepository = registrationTokenRepository;
        this.accountRepository = accountRepository;
        this.accountRoleRepository = accountRoleRepository;
        this.tokenCryptoService = tokenCryptoService;
        this.sessionIssuanceService = sessionIssuanceService;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional(readOnly = true)
    public PendingRegistrationInfo validateRegistrationToken(String rawRegistrationToken) {
        if (rawRegistrationToken == null || rawRegistrationToken.isBlank()) {
            throw IdentityException.invalidRegistrationToken();
        }
        Instant now = Instant.now();
        String tokenHash = tokenCryptoService.hashOpaqueToken(rawRegistrationToken);

        RegistrationToken token = registrationTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(IdentityException::invalidRegistrationToken);
        if (token.isConsumed() || token.isExpired(now)) {
            throw IdentityException.invalidRegistrationToken();
        }

        Account account = accountRepository.findById(token.getAccountId())
                .orElseThrow(IdentityException::invalidRegistrationToken);
        if (!account.isActive()) {
            throw IdentityException.accountUnavailable();
        }
        if (account.isRegistrationCompleted()) {
            throw IdentityException.invalidRegistrationToken();
        }

        return new PendingRegistrationInfo(account.getId(), account.getPhoneNumber());
    }

    @Override
    @Transactional
    public IssuedSessionResult finalizeConsumerRegistration(
            String rawRegistrationToken, String deviceId, String ipAddress) {
        if (rawRegistrationToken == null || rawRegistrationToken.isBlank()) {
            throw IdentityException.invalidRegistrationToken();
        }
        Instant now = Instant.now();
        String tokenHash = tokenCryptoService.hashOpaqueToken(rawRegistrationToken);

        RegistrationToken token = registrationTokenRepository.findByTokenHashForUpdate(tokenHash)
                .orElseThrow(IdentityException::invalidRegistrationToken);
        if (token.isConsumed() || token.isExpired(now)) {
            throw IdentityException.invalidRegistrationToken();
        }

        Account account = accountRepository.findByIdForUpdate(token.getAccountId())
                .orElseThrow(IdentityException::invalidRegistrationToken);
        if (!account.isActive()) {
            throw IdentityException.accountUnavailable();
        }
        if (account.isRegistrationCompleted()) {
            throw IdentityException.invalidRegistrationToken();
        }

        token.markConsumed(now);
        account.completeRegistration(now);
        account.recordLogin(now);

        if (!accountRoleRepository.existsByAccountIdAndRole(account.getId(), RoleName.CUSTOMER)) {
            accountRoleRepository.save(new AccountRole(account.getId(), RoleName.CUSTOMER));
        }

        List<RoleName> roles = accountRoleRepository.findAllByAccountId(account.getId())
                .stream()
                .map(AccountRole::getRole)
                .toList();

        IssuedSessionResult result = sessionIssuanceService.issueNewSession(
                account, roles, deviceId, ipAddress, now);

        eventPublisher.publishEvent(new ConsumerRegistrationCompletedEvent(account.getId(), now));
        return result;
    }
}
