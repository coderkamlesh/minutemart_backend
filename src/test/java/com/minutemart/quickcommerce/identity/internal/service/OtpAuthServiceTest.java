package com.minutemart.quickcommerce.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.identity.internal.config.OtpProperties;
import com.minutemart.quickcommerce.identity.internal.entity.Account;
import com.minutemart.quickcommerce.identity.internal.entity.AccountRole;
import com.minutemart.quickcommerce.identity.internal.entity.OtpChallenge;
import com.minutemart.quickcommerce.identity.internal.entity.RegistrationToken;
import com.minutemart.quickcommerce.identity.internal.enums.AccountStatus;
import com.minutemart.quickcommerce.identity.internal.enums.OtpPurpose;
import com.minutemart.quickcommerce.identity.internal.exception.IdentityException;
import com.minutemart.quickcommerce.identity.internal.exception.RateLimitExceededException;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRepository;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRoleRepository;
import com.minutemart.quickcommerce.identity.internal.repository.OtpChallengeRepository;
import com.minutemart.quickcommerce.identity.internal.repository.RegistrationTokenRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

class OtpAuthServiceTest {

    private static final String HMAC_SECRET = "test-only-otp-hmac-secret-at-least-32-bytes!";

    private TokenCryptoService tokenCryptoService;
    private OtpSender otpSender;
    private OtpChallengeRepository otpChallengeRepository;
    private AccountRepository accountRepository;
    private AccountRoleRepository accountRoleRepository;
    private RegistrationTokenRepository registrationTokenRepository;
    private AccountProvisioningService accountProvisioningService;
    private SessionIssuanceService sessionIssuanceService;
    private OtpRequestService otpRequestService;
    private OtpAuthService otpAuthService;

    @BeforeEach
    void setUp() {
        OtpProperties otpProperties = new OtpProperties(
                Duration.ofMinutes(5),
                5,
                Duration.ofSeconds(60),
                5,
                Duration.ofMinutes(10),
                HMAC_SECRET);
        tokenCryptoService = new TokenCryptoService(otpProperties);
        otpSender = mock(OtpSender.class);
        otpChallengeRepository = mock(OtpChallengeRepository.class);
        accountRepository = mock(AccountRepository.class);
        accountRoleRepository = mock(AccountRoleRepository.class);
        registrationTokenRepository = mock(RegistrationTokenRepository.class);
        accountProvisioningService = mock(AccountProvisioningService.class);
        sessionIssuanceService = mock(SessionIssuanceService.class);

        otpRequestService = new OtpRequestService(
                new PhoneNumberNormalizer(),
                tokenCryptoService,
                otpSender,
                otpProperties,
                otpChallengeRepository,
                new OtpRateLimiter(otpChallengeRepository, otpProperties),
                passThroughTransactionTemplate());

        otpAuthService = new OtpAuthService(
                tokenCryptoService,
                otpProperties,
                otpChallengeRepository,
                accountRepository,
                new AccountRoleService(accountRoleRepository),
                registrationTokenRepository,
                accountProvisioningService,
                sessionIssuanceService,
                passThroughTransactionTemplate());
    }

    @Test
    void requestOtpNormalizesPhoneSavesChallengeAndSendsOtp() {
        UUID challengeId = UUID.randomUUID();
        when(otpChallengeRepository.findTopByDestinationAndPurposeOrderByCreatedAtDesc("+919876543210", "CONSUMER_AUTH"))
                .thenReturn(Optional.empty());
        when(otpChallengeRepository.countByDestinationAndPurposeAndCreatedAtAfter(eq("+919876543210"), eq("CONSUMER_AUTH"), any()))
                .thenReturn(0L);
        when(otpChallengeRepository.save(any(OtpChallenge.class))).thenAnswer(inv -> {
            OtpChallenge challenge = inv.getArgument(0);
            ReflectionTestUtils.setField(challenge, "id", challengeId);
            return challenge;
        });

        OtpRequestService.OtpRequestResult result = otpRequestService.requestOtp("98765 43210");

        assertThat(result.challengeId()).isEqualTo(challengeId);
        assertThat(result.retryAfterSeconds()).isEqualTo(60L);
        ArgumentCaptor<String> codeCaptor = ArgumentCaptor.forClass(String.class);
        verify(otpSender).send(eq("+919876543210"), codeCaptor.capture());
        assertThat(codeCaptor.getValue()).matches("\\d{6}");
    }

    @Test
    void requestOtpRejectsWithinResendCooldown() {
        Instant now = Instant.now();
        OtpChallenge recent = new OtpChallenge(
                "+919876543210", "hash", OtpPurpose.CONSUMER_AUTH.name(),
                now.plusSeconds(300), now.minusSeconds(10));
        when(otpChallengeRepository.findTopByDestinationAndPurposeOrderByCreatedAtDesc("+919876543210", "CONSUMER_AUTH"))
                .thenReturn(Optional.of(recent));

        assertThatThrownBy(() -> otpRequestService.requestOtp("+919876543210"))
                .isInstanceOf(RateLimitExceededException.class)
                .satisfies(ex -> {
                    RateLimitExceededException rateLimit = (RateLimitExceededException) ex;
                    assertThat(rateLimit.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    assertThat(rateLimit.getCode().name()).isEqualTo("OTP_COOLDOWN_ACTIVE");
                    assertThat(rateLimit.getRetryAfterSeconds()).isGreaterThanOrEqualTo(1L);
                });
        verify(otpSender, never()).send(any(), any());
    }

    @Test
    void requestOtpDeletesChallengeAndThrows503WhenDeliveryFails() {
        UUID challengeId = UUID.randomUUID();
        when(otpChallengeRepository.findTopByDestinationAndPurposeOrderByCreatedAtDesc("+919876543210", "CONSUMER_AUTH"))
                .thenReturn(Optional.empty());
        when(otpChallengeRepository.countByDestinationAndPurposeAndCreatedAtAfter(eq("+919876543210"), eq("CONSUMER_AUTH"), any()))
                .thenReturn(0L);
        when(otpChallengeRepository.save(any(OtpChallenge.class))).thenAnswer(inv -> {
            OtpChallenge challenge = inv.getArgument(0);
            ReflectionTestUtils.setField(challenge, "id", challengeId);
            return challenge;
        });
        doThrow(new RuntimeException("SMS gateway down")).when(otpSender).send(eq("+919876543210"), any());

        assertThatThrownBy(() -> otpRequestService.requestOtp("+919876543210"))
                .isInstanceOf(IdentityException.class)
                .satisfies(ex -> assertThat(((IdentityException) ex).getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));

        verify(otpChallengeRepository).deleteById(challengeId);
    }

    @Test
    void verifyOtpIncrementsAttemptsOnMismatchAndThrows401() {
        UUID challengeId = UUID.randomUUID();
        Instant now = Instant.now();
        String hash = tokenCryptoService.hashOtp("+919876543210", "123456");
        OtpChallenge challenge = new OtpChallenge(
                "+919876543210", hash, OtpPurpose.CONSUMER_AUTH.name(), now.plusSeconds(300), now);
        ReflectionTestUtils.setField(challenge, "id", challengeId);

        when(otpChallengeRepository.findByIdForUpdate(challengeId)).thenReturn(Optional.of(challenge));

        assertThatThrownBy(() -> otpAuthService.verifyOtp(challengeId, "000000", "web", "127.0.0.1"))
                .isInstanceOf(IdentityException.class)
                .satisfies(ex -> assertThat(((IdentityException) ex).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));

        assertThat(challenge.getAttempts()).isEqualTo(1);
        assertThat(challenge.isConsumed()).isFalse();
    }

    @Test
    void verifyOtpReturnsRegistrationRequiredForIncompleteConsumer() {
        UUID challengeId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        Instant now = Instant.now();
        String hash = tokenCryptoService.hashOtp("+919876543210", "654321");
        OtpChallenge challenge = new OtpChallenge(
                "+919876543210", hash, OtpPurpose.CONSUMER_AUTH.name(), now.plusSeconds(300), now);
        ReflectionTestUtils.setField(challenge, "id", challengeId);

        Account account = new Account(null, "+919876543210", null);
        ReflectionTestUtils.setField(account, "id", accountId);

        when(otpChallengeRepository.findByIdForUpdate(challengeId)).thenReturn(Optional.of(challenge));
        when(accountProvisioningService.findOrCreateAccountId("+919876543210")).thenReturn(accountId);
        when(accountRepository.findByIdForUpdate(accountId)).thenReturn(Optional.of(account));
        when(registrationTokenRepository.save(any(RegistrationToken.class))).thenAnswer(inv -> inv.getArgument(0));

        OtpAuthService.OtpVerifyResult result = otpAuthService.verifyOtp(challengeId, "654321", "web", "127.0.0.1");

        assertThat(result).isInstanceOf(OtpAuthService.OtpVerifyResult.RegistrationRequired.class);
        OtpAuthService.OtpVerifyResult.RegistrationRequired pending =
                (OtpAuthService.OtpVerifyResult.RegistrationRequired) result;
        assertThat(pending.registrationToken()).isNotBlank();
        assertThat(account.isPhoneVerified()).isTrue();
        assertThat(account.getLastLoginAt()).isNull();
        assertThat(challenge.isConsumed()).isTrue();
        verify(sessionIssuanceService, never()).issueNewSession(any(), any(), any(), any(), any());
    }

    @Test
    void verifyOtpIssuesSessionImmediatelyForCompletedConsumer() {
        UUID challengeId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        Instant now = Instant.now();
        String hash = tokenCryptoService.hashOtp("+919876543210", "112233");
        OtpChallenge challenge = new OtpChallenge(
                "+919876543210", hash, OtpPurpose.CONSUMER_AUTH.name(), now.plusSeconds(300), now);
        ReflectionTestUtils.setField(challenge, "id", challengeId);

        Account account = new Account(null, "+919876543210", null);
        ReflectionTestUtils.setField(account, "id", accountId);
        account.completeRegistration(now.minusSeconds(3600));

        IssuedSessionResult issued = new IssuedSessionResult(accountId, "jwt-token", 600, "mm_refresh=abc");
        when(otpChallengeRepository.findByIdForUpdate(challengeId)).thenReturn(Optional.of(challenge));
        when(accountProvisioningService.findOrCreateAccountId("+919876543210")).thenReturn(accountId);
        when(accountRepository.findByIdForUpdate(accountId)).thenReturn(Optional.of(account));
        when(accountRoleRepository.findAllByAccountId(accountId))
                .thenReturn(List.of(new AccountRole(accountId, RoleName.CUSTOMER)));
        when(sessionIssuanceService.issueNewSession(eq(account), eq(List.of(RoleName.CUSTOMER)), eq("web"), eq("127.0.0.1"), any()))
                .thenReturn(issued);

        OtpAuthService.OtpVerifyResult result = otpAuthService.verifyOtp(challengeId, "112233", "web", "127.0.0.1");

        assertThat(result).isInstanceOf(OtpAuthService.OtpVerifyResult.Authenticated.class);
        assertThat(((OtpAuthService.OtpVerifyResult.Authenticated) result).session()).isEqualTo(issued);
        assertThat(account.getLastLoginAt()).isNotNull();
    }

    @Test
    void verifyOtpRejectsBlockedAccount() {
        UUID challengeId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        Instant now = Instant.now();
        String hash = tokenCryptoService.hashOtp("+919876543210", "112233");
        OtpChallenge challenge = new OtpChallenge(
                "+919876543210", hash, OtpPurpose.CONSUMER_AUTH.name(), now.plusSeconds(300), now);
        ReflectionTestUtils.setField(challenge, "id", challengeId);

        Account blocked = new Account(null, "+919876543210", null);
        ReflectionTestUtils.setField(blocked, "id", accountId);
        ReflectionTestUtils.setField(blocked, "status", AccountStatus.BLOCKED);

        when(otpChallengeRepository.findByIdForUpdate(challengeId)).thenReturn(Optional.of(challenge));
        when(accountProvisioningService.findOrCreateAccountId("+919876543210")).thenReturn(accountId);
        when(accountRepository.findByIdForUpdate(accountId)).thenReturn(Optional.of(blocked));

        assertThatThrownBy(() -> otpAuthService.verifyOtp(challengeId, "112233", "web", "127.0.0.1"))
                .isInstanceOf(IdentityException.class)
                .satisfies(ex -> assertThat(((IdentityException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    private static TransactionTemplate passThroughTransactionTemplate() {
        return new TransactionTemplate() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                return action.doInTransaction(new SimpleTransactionStatus());
            }
        };
    }
}
