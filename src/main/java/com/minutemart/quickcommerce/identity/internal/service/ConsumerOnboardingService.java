package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.api.ConsumerOnboardingApi;
import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import com.minutemart.quickcommerce.identity.api.PendingRegistrationInfo;
import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.identity.events.ConsumerRegistrationCompletedEvent;
import com.minutemart.quickcommerce.identity.internal.entity.Account;
import com.minutemart.quickcommerce.identity.internal.entity.AccountRole;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRoleRepository;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ConsumerOnboardingService implements ConsumerOnboardingApi {

    private final RegistrationCredentials credentials;
    private final AccountRoleRepository accountRoleRepository;
    private final SessionIssuanceService sessionIssuanceService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(readOnly = true)
    public PendingRegistrationInfo validateRegistrationToken(String rawRegistrationToken) {
        return credentials.validate(rawRegistrationToken);
    }

    @Override
    @Transactional
    public IssuedSessionResult finalizeConsumerRegistration(
            String rawRegistrationToken, String deviceId, String ipAddress) {
        Account account = credentials.consume(rawRegistrationToken);
        Instant now = Instant.now();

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
