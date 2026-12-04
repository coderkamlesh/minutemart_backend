package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.identity.internal.config.OtpProperties;
import com.minutemart.quickcommerce.identity.internal.entity.Account;
import com.minutemart.quickcommerce.identity.internal.entity.AccountRole;
import com.minutemart.quickcommerce.identity.internal.entity.OtpChallenge;
import com.minutemart.quickcommerce.identity.internal.entity.RegistrationToken;
import com.minutemart.quickcommerce.identity.internal.enums.IdentityErrorCode;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class OtpAuthService {

    private static final Logger log = LoggerFactory.getLogger(OtpAuthService.class);
    private static final Duration RATE_LIMIT_WINDOW = Duration.ofHours(1);

    private final PhoneNumberNormalizer phoneNumberNormalizer;
    private final TokenCryptoService tokenCryptoService;
    private final OtpSender otpSender;
    private final OtpProperties otpProperties;
    private final OtpChallengeRepository otpChallengeRepository;
    private final AccountRepository accountRepository;
    private final AccountRoleRepository accountRoleRepository;
    private final RegistrationTokenRepository registrationTokenRepository;
    private final AccountProvisioningService accountProvisioningService;
    private final SessionIssuanceService sessionIssuanceService;
    private final TransactionTemplate transactionTemplate;

    public OtpAuthService(
            PhoneNumberNormalizer phoneNumberNormalizer,
            TokenCryptoService tokenCryptoService,
            OtpSender otpSender,
            OtpProperties otpProperties,
            OtpChallengeRepository otpChallengeRepository,
            AccountRepository accountRepository,
            AccountRoleRepository accountRoleRepository,
            RegistrationTokenRepository registrationTokenRepository,
            AccountProvisioningService accountProvisioningService,
            SessionIssuanceService sessionIssuanceService,
            TransactionTemplate transactionTemplate) {
        this.phoneNumberNormalizer = phoneNumberNormalizer;
        this.tokenCryptoService = tokenCryptoService;
        this.otpSender = otpSender;
        this.otpProperties = otpProperties;
        this.otpChallengeRepository = otpChallengeRepository;
        this.accountRepository = accountRepository;
        this.accountRoleRepository = accountRoleRepository;
        this.registrationTokenRepository = registrationTokenRepository;
        this.accountProvisioningService = accountProvisioningService;
        this.sessionIssuanceService = sessionIssuanceService;
        this.transactionTemplate = transactionTemplate;
    }

    public OtpRequestResult requestOtp(String rawMobileNumber) {
        String normalizedPhone = phoneNumberNormalizer.normalize(rawMobileNumber);
        String purpose = OtpPurpose.CONSUMER_AUTH.name();
        Instant now = Instant.now();

        CreatedChallenge created = transactionTemplate.execute(status -> {
            Optional<OtpChallenge> latest = otpChallengeRepository
                    .findTopByDestinationAndPurposeOrderByCreatedAtDesc(normalizedPhone, purpose);
            if (latest.isPresent()) {
                Instant cooldownUntil = latest.get().getCreatedAt().plus(otpProperties.resendCooldown());
                if (now.isBefore(cooldownUntil)) {
                    long retryAfter = Math.max(1L, Duration.between(now, cooldownUntil).toSeconds());
                    throw new RateLimitExceededException(
                            IdentityErrorCode.OTP_COOLDOWN_ACTIVE,
                            retryAfter);
                }
            }

            long recentCount = otpChallengeRepository.countByDestinationAndPurposeAndCreatedAtAfter(
                    normalizedPhone, purpose, now.minus(RATE_LIMIT_WINDOW));
            if (recentCount >= otpProperties.maxRequestsPerHour()) {
                throw new RateLimitExceededException(
                        IdentityErrorCode.OTP_RATE_LIMIT_EXCEEDED,
                        otpProperties.resendCooldown().toSeconds());
            }

            String rawOtp = tokenCryptoService.generateNumericOtp();
            String codeHash = tokenCryptoService.hashOtp(normalizedPhone, rawOtp);
            Instant expiresAt = now.plus(otpProperties.ttl());
            OtpChallenge saved = otpChallengeRepository.save(
                    new OtpChallenge(normalizedPhone, codeHash, purpose, expiresAt, now));
            return new CreatedChallenge(saved.getId(), rawOtp, expiresAt);
        });

        if (created == null) {
            throw IdentityException.otpDeliveryFailed();
        }

        // Keep SMS delivery strictly outside any open database transaction.
        try {
            otpSender.send(normalizedPhone, created.rawOtp());
        } catch (RuntimeException ex) {
            log.warn("OTP delivery failed for challengeId={}", created.challengeId(), ex);
            transactionTemplate.executeWithoutResult(status ->
                    otpChallengeRepository.deleteById(created.challengeId()));
            throw IdentityException.otpDeliveryFailed();
        }

        return new OtpRequestResult(
                created.challengeId(),
                created.expiresAt(),
                otpProperties.resendCooldown().toSeconds());
    }

    public OtpVerifyResult verifyOtp(UUID challengeId, String otpCode, String deviceId, String ipAddress) {
        Instant now = Instant.now();

        VerifyOutcome outcome = transactionTemplate.execute(status -> {
            Optional<OtpChallenge> lockedChallenge = otpChallengeRepository.findByIdForUpdate(challengeId);
            if (lockedChallenge.isEmpty()) {
                return VerifyOutcome.INVALID;
            }

            OtpChallenge challenge = lockedChallenge.get();
            if (!OtpPurpose.CONSUMER_AUTH.name().equals(challenge.getPurpose())
                    || challenge.isConsumed()
                    || challenge.isExpired(now)
                    || challenge.isExhausted(otpProperties.maxAttempts())) {
                return VerifyOutcome.INVALID;
            }

            if (!tokenCryptoService.verifyOtp(challenge.getDestination(), otpCode, challenge.getCodeHash())) {
                // Returning normally commits the failed-attempt increment before throwing 401.
                challenge.recordFailedAttempt();
                return VerifyOutcome.INVALID;
            }

            challenge.markConsumed(now);

            UUID accountId = accountProvisioningService.findOrCreateAccountId(challenge.getDestination());
            Account account = accountRepository.findByIdForUpdate(accountId)
                    .orElseThrow(IdentityException::invalidOtp);

            if (!account.isActive()) {
                throw IdentityException.accountUnavailable();
            }

            account.markPhoneVerified();

            if (account.isRegistrationCompleted()) {
                account.recordLogin(now);
                List<RoleName> roles = resolveRoles(account.getId());
                IssuedSessionResult session = sessionIssuanceService.issueNewSession(
                        account, roles, deviceId, ipAddress, now);
                return new VerifyOutcome.Authenticated(session);
            }

            String rawRegistrationToken = tokenCryptoService.generateOpaqueToken();
            String tokenHash = tokenCryptoService.hashOpaqueToken(rawRegistrationToken);
            Instant expiresAt = now.plus(otpProperties.registrationTokenTtl());
            registrationTokenRepository.save(
                    new RegistrationToken(account.getId(), tokenHash, expiresAt, now));

            return new VerifyOutcome.RegistrationRequired(rawRegistrationToken, expiresAt);
        });

        if (outcome instanceof VerifyOutcome.Authenticated authenticated) {
            return new OtpVerifyResult.Authenticated(authenticated.session());
        }
        if (outcome instanceof VerifyOutcome.RegistrationRequired registrationRequired) {
            return new OtpVerifyResult.RegistrationRequired(
                    registrationRequired.registrationToken(),
                    registrationRequired.expiresAt());
        }
        throw IdentityException.invalidOtp();
    }

    private List<RoleName> resolveRoles(UUID accountId) {
        List<RoleName> roles = accountRoleRepository.findAllByAccountId(accountId)
                .stream()
                .map(AccountRole::getRole)
                .toList();
        if (roles.isEmpty()) {
            accountRoleRepository.save(new AccountRole(accountId, RoleName.CUSTOMER));
            return List.of(RoleName.CUSTOMER);
        }
        return roles;
    }

    private record CreatedChallenge(UUID challengeId, String rawOtp, Instant expiresAt) {
    }

    private sealed interface VerifyOutcome {
        Invalid INVALID = new Invalid();

        record Invalid() implements VerifyOutcome {
        }

        record Authenticated(IssuedSessionResult session) implements VerifyOutcome {
        }

        record RegistrationRequired(String registrationToken, Instant expiresAt) implements VerifyOutcome {
        }
    }

    public record OtpRequestResult(UUID challengeId, Instant expiresAt, long retryAfterSeconds) {
    }

    public sealed interface OtpVerifyResult {
        record Authenticated(IssuedSessionResult session) implements OtpVerifyResult {
        }

        record RegistrationRequired(String registrationToken, Instant expiresAt) implements OtpVerifyResult {
        }
    }
}
