package com.minutemart.quickcommerce.identity.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.identity.api.SellerOnboardingApi;
import com.minutemart.quickcommerce.identity.internal.config.OtpProperties;
import com.minutemart.quickcommerce.identity.internal.entity.Account;
import com.minutemart.quickcommerce.identity.internal.entity.OtpChallenge;
import com.minutemart.quickcommerce.identity.internal.enums.IdentityErrorCode;
import com.minutemart.quickcommerce.identity.internal.enums.OtpPurpose;
import com.minutemart.quickcommerce.identity.internal.exception.IdentityException;
import com.minutemart.quickcommerce.identity.internal.exception.RateLimitExceededException;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRepository;
import com.minutemart.quickcommerce.identity.internal.repository.OtpChallengeRepository;
import com.minutemart.quickcommerce.identity.internal.repository.SessionRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("dev")
class IdentityConcurrencyIntegrationTests {

    @Autowired
    private SellerOnboardingApi sellerOnboarding;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    private OtpAuthService otpAuthService;

    @Autowired
    private OtpRequestService otpRequestService;

    @Autowired
    private AccountProvisioningService accountProvisioningService;

    @Autowired
    private SessionIssuanceService sessionIssuanceService;

    @Autowired
    private SessionLifecycleService sessionLifecycleService;

    @Autowired
    private TokenCryptoService tokenCryptoService;

    @Autowired
    private OtpProperties otpProperties;

    @Autowired
    private OtpChallengeRepository otpChallengeRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private SessionRepository sessionRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private final List<UUID> createdChallengeIds = new CopyOnWriteArrayList<>();
    private final List<String> createdPhoneNumbers = new CopyOnWriteArrayList<>();

    @AfterEach
    void cleanupTestRecords() {
        transactionTemplate.executeWithoutResult(status -> {
            if (!createdChallengeIds.isEmpty()) {
                otpChallengeRepository.deleteAllById(createdChallengeIds);
            }
            for (String phone : createdPhoneNumbers) {
                accountRepository.findByPhoneNumber(phone).ifPresent(accountRepository::delete);
            }
        });
        createdChallengeIds.clear();
        createdPhoneNumbers.clear();
    }

    @Test
    void applicantTokenIsSingleUseAndNeitherRefreshNorNextLoginCreatesARole() {
        String phone = randomIndianMobile();
        createdPhoneNumbers.add(phone);
        var pending = (OtpAuthService.OtpVerifyResult.RegistrationRequired) verifyApplicantPhone(phone);
        var session = sellerOnboarding.startApplicantSession(pending.registrationToken(), "web", "198.51.100.55");
        assertThat(jwtDecoder.decode(session.accessToken()).getClaimAsStringList("roles")).isEmpty();
        assertThatThrownBy(() -> sellerOnboarding.startApplicantSession(
                pending.registrationToken(), "web", "198.51.100.55"))
                .isInstanceOf(IdentityException.class);

        var refreshed = sessionLifecycleService.refresh(extractCookieValue(session.refreshCookieHeader()));
        assertThat(jwtDecoder.decode(refreshed.accessToken()).getClaimAsStringList("roles")).isEmpty();
        var login = (OtpAuthService.OtpVerifyResult.Authenticated) verifyApplicantPhone(phone);
        assertThat(login.session().accountId()).isEqualTo(session.accountId());
        assertThat(jwtDecoder.decode(login.session().accessToken()).getClaimAsStringList("roles")).isEmpty();
    }

    private OtpAuthService.OtpVerifyResult verifyApplicantPhone(String phone) {
        Instant now = Instant.now();
        var challenge = otpChallengeRepository.save(new OtpChallenge(
                phone, tokenCryptoService.hashOtp(phone, "654321"), OtpPurpose.CONSUMER_AUTH.name(),
                now.plusSeconds(300), now, "198.51.100.55"));
        createdChallengeIds.add(challenge.getId());
        return otpAuthService.verifyOtp(challenge.getId(), "654321", "web", "198.51.100.55");
    }

    @Test
    void concurrentOtpVerificationSucceedsOnlyOnce() throws Exception {
        String phone = randomIndianMobile();
        createdPhoneNumbers.add(phone);
        String rawOtp = "654321";
        Instant now = Instant.now();

        OtpChallenge challenge = otpChallengeRepository.save(new OtpChallenge(
                phone,
                tokenCryptoService.hashOtp(phone, rawOtp),
                OtpPurpose.CONSUMER_AUTH.name(),
                now.plusSeconds(300),
                now,
                "198.51.100.10"));
        createdChallengeIds.add(challenge.getId());

        int threads = 6;
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger invalidOtpFailures = new AtomicInteger();

        runConcurrently(threads, () -> {
            try {
                otpAuthService.verifyOtp(challenge.getId(), rawOtp, "device-concurrent", "198.51.100.10");
                successes.incrementAndGet();
            } catch (IdentityException ex) {
                if (ex.getCode() == IdentityErrorCode.INVALID_OTP) {
                    invalidOtpFailures.incrementAndGet();
                } else {
                    throw ex;
                }
            }
        });

        assertThat(successes.get()).isEqualTo(1);
        assertThat(invalidOtpFailures.get()).isEqualTo(threads - 1);
        assertThat(otpChallengeRepository.findById(challenge.getId()).orElseThrow().isConsumed()).isTrue();
    }

    @Test
    void concurrentFirstLoginAccountProvisioningCreatesSingleAccount() throws Exception {
        String phone = randomIndianMobile();
        createdPhoneNumbers.add(phone);

        int threads = 6;
        List<UUID> returnedIds = new CopyOnWriteArrayList<>();

        runConcurrently(threads, () -> returnedIds.add(accountProvisioningService.findOrCreateAccountId(phone)));

        assertThat(returnedIds).hasSize(threads);
        assertThat(Set.copyOf(returnedIds)).hasSize(1);
        assertThat(accountRepository.findByPhoneNumber(phone)).isPresent();
    }

    @Test
    void concurrentRefreshTokenRaceRevokesSessionFamilyOnReplay() throws Exception {
        String phone = randomIndianMobile();
        createdPhoneNumbers.add(phone);
        Instant now = Instant.now();

        Account account = transactionTemplate.execute(status -> {
            Account created = new Account(null, phone, null);
            created.markPhoneVerified();
            created.completeRegistration(now);
            return accountRepository.saveAndFlush(created);
        });
        assertThat(account).isNotNull();

        IssuedSessionResult initialSession = transactionTemplate.execute(status ->
                sessionIssuanceService.issueNewSession(account, List.of(RoleName.CUSTOMER), "dev-1", "198.51.100.20", now));
        assertThat(initialSession).isNotNull();
        String initialRawToken = extractCookieValue(initialSession.refreshCookieHeader());

        List<IssuedSessionResult> rotatedResults = new CopyOnWriteArrayList<>();
        AtomicInteger replayRejections = new AtomicInteger();

        runConcurrently(2, () -> {
            try {
                rotatedResults.add(sessionLifecycleService.refresh(initialRawToken));
            } catch (IdentityException ex) {
                if (ex.getCode() == IdentityErrorCode.INVALID_REFRESH_TOKEN) {
                    replayRejections.incrementAndGet();
                } else {
                    throw ex;
                }
            }
        });

        assertThat(rotatedResults).hasSize(1);
        assertThat(replayRejections.get()).isEqualTo(1);

        // Revocation from the losing replay thread must have committed, invalidating even the rotated successor token.
        String rotatedRawToken = extractCookieValue(rotatedResults.getFirst().refreshCookieHeader());
        assertThatThrownBy(() -> sessionLifecycleService.refresh(rotatedRawToken))
                .isInstanceOf(IdentityException.class)
                .extracting("code")
                .isEqualTo(IdentityErrorCode.INVALID_REFRESH_TOKEN);

        List<com.minutemart.quickcommerce.identity.internal.entity.Session> activeSessions =
                transactionTemplate.execute(status -> sessionRepository.findActiveByAccountIdForUpdate(account.getId()));
        assertThat(activeSessions).isEmpty();
    }

    @Test
    void perIpOtpRateLimitBlocksExcessRequestsFromSameIp() {
        String testIp = "203.0.113." + ThreadLocalRandom.current().nextInt(1, 250);
        Instant now = Instant.now();

        for (int i = 0; i < otpProperties.maxRequestsPerIpPerHour(); i++) {
            String phone = randomIndianMobile();
            OtpChallenge saved = otpChallengeRepository.save(new OtpChallenge(
                    phone,
                    tokenCryptoService.hashOtp(phone, "123456"),
                    OtpPurpose.CONSUMER_AUTH.name(),
                    now.plusSeconds(300),
                    now,
                    testIp));
            createdChallengeIds.add(saved.getId());
        }

        String nextPhone = randomIndianMobile();
        assertThatThrownBy(() -> otpRequestService.requestOtp(nextPhone, testIp))
                .isInstanceOf(RateLimitExceededException.class)
                .extracting("code")
                .isEqualTo(IdentityErrorCode.OTP_RATE_LIMIT_EXCEEDED);
    }

    private static void runConcurrently(int threadCount, Runnable task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>(threadCount);

        try {
            for (int i = 0; i < threadCount; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    try {
                        if (!start.await(10, TimeUnit.SECONDS)) {
                            throw new IllegalStateException("Timed out waiting for concurrent start.");
                        }
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(ex);
                    }
                    task.run();
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            for (Future<?> future : futures) {
                future.get(15, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    private static String randomIndianMobile() {
        long suffix = ThreadLocalRandom.current().nextLong(100_000_000L, 999_999_999L);
        return "7" + suffix;
    }

    private static String extractCookieValue(String setCookieHeader) {
        String firstSegment = setCookieHeader.split(";", 2)[0];
        int eqIndex = firstSegment.indexOf('=');
        return firstSegment.substring(eqIndex + 1);
    }
}
