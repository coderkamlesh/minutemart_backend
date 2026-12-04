package com.minutemart.quickcommerce.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import com.minutemart.quickcommerce.identity.api.PendingRegistrationInfo;
import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.identity.events.ConsumerRegistrationCompletedEvent;
import com.minutemart.quickcommerce.identity.internal.config.OtpProperties;
import com.minutemart.quickcommerce.identity.internal.entity.Account;
import com.minutemart.quickcommerce.identity.internal.entity.AccountRole;
import com.minutemart.quickcommerce.identity.internal.entity.RegistrationToken;
import com.minutemart.quickcommerce.identity.internal.exception.IdentityException;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRepository;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRoleRepository;
import com.minutemart.quickcommerce.identity.internal.repository.RegistrationTokenRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

class ConsumerOnboardingServiceTest {

    private RegistrationTokenRepository registrationTokenRepository;
    private AccountRepository accountRepository;
    private AccountRoleRepository accountRoleRepository;
    private TokenCryptoService tokenCryptoService;
    private SessionIssuanceService sessionIssuanceService;
    private ApplicationEventPublisher eventPublisher;
    private ConsumerOnboardingService service;

    @BeforeEach
    void setUp() {
        registrationTokenRepository = mock(RegistrationTokenRepository.class);
        accountRepository = mock(AccountRepository.class);
        accountRoleRepository = mock(AccountRoleRepository.class);
        tokenCryptoService = new TokenCryptoService(new OtpProperties(
                Duration.ofMinutes(5), 5, Duration.ofSeconds(60), 5, Duration.ofMinutes(10),
                "test-only-otp-hmac-secret-at-least-32-bytes!"));
        sessionIssuanceService = mock(SessionIssuanceService.class);
        eventPublisher = mock(ApplicationEventPublisher.class);
        service = new ConsumerOnboardingService(
                registrationTokenRepository,
                accountRepository,
                accountRoleRepository,
                tokenCryptoService,
                sessionIssuanceService,
                eventPublisher);
    }

    @Test
    void validateRegistrationTokenReturnsPendingInfo() {
        UUID accountId = UUID.randomUUID();
        String rawToken = tokenCryptoService.generateOpaqueToken();
        String hash = tokenCryptoService.hashOpaqueToken(rawToken);
        Instant now = Instant.now();

        RegistrationToken token = new RegistrationToken(accountId, hash, now.plusSeconds(300), now);
        Account account = new Account(null, "+919876543210", null);
        ReflectionTestUtils.setField(account, "id", accountId);

        when(registrationTokenRepository.findByTokenHash(hash)).thenReturn(Optional.of(token));
        when(accountRepository.findById(accountId)).thenReturn(Optional.of(account));

        PendingRegistrationInfo info = service.validateRegistrationToken(rawToken);

        assertThat(info.accountId()).isEqualTo(accountId);
        assertThat(info.phoneNumber()).isEqualTo("+919876543210");
    }

    @Test
    void validateRegistrationTokenRejectsExpiredToken() {
        UUID accountId = UUID.randomUUID();
        String rawToken = tokenCryptoService.generateOpaqueToken();
        String hash = tokenCryptoService.hashOpaqueToken(rawToken);
        Instant now = Instant.now();

        RegistrationToken expired = new RegistrationToken(accountId, hash, now.minusSeconds(1), now.minusSeconds(600));
        when(registrationTokenRepository.findByTokenHash(hash)).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.validateRegistrationToken(rawToken))
                .isInstanceOf(IdentityException.class)
                .satisfies(ex -> assertThat(((IdentityException) ex).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void finalizeConsumerRegistrationConsumesTokenAssignsRoleIssuesSessionAndPublishesEvent() {
        UUID accountId = UUID.randomUUID();
        String rawToken = tokenCryptoService.generateOpaqueToken();
        String hash = tokenCryptoService.hashOpaqueToken(rawToken);
        Instant now = Instant.now();

        RegistrationToken token = new RegistrationToken(accountId, hash, now.plusSeconds(300), now);
        Account account = new Account(null, "+919876543210", null);
        ReflectionTestUtils.setField(account, "id", accountId);
        IssuedSessionResult expected = new IssuedSessionResult(accountId, "jwt", 600, "mm_refresh=xyz");

        when(registrationTokenRepository.findByTokenHashForUpdate(hash)).thenReturn(Optional.of(token));
        when(accountRepository.findByIdForUpdate(accountId)).thenReturn(Optional.of(account));
        when(accountRoleRepository.existsByAccountIdAndRole(accountId, RoleName.CUSTOMER)).thenReturn(false);
        when(accountRoleRepository.findAllByAccountId(accountId))
                .thenReturn(List.of(new AccountRole(accountId, RoleName.CUSTOMER)));
        when(sessionIssuanceService.issueNewSession(eq(account), eq(List.of(RoleName.CUSTOMER)), eq("web"), eq("127.0.0.1"), any()))
                .thenReturn(expected);

        IssuedSessionResult result = service.finalizeConsumerRegistration(rawToken, "web", "127.0.0.1");

        assertThat(result).isEqualTo(expected);
        assertThat(token.isConsumed()).isTrue();
        assertThat(account.isRegistrationCompleted()).isTrue();
        assertThat(account.getLastLoginAt()).isNotNull();
        verify(accountRoleRepository).save(any(AccountRole.class));
        verify(eventPublisher).publishEvent(any(ConsumerRegistrationCompletedEvent.class));
    }
}
