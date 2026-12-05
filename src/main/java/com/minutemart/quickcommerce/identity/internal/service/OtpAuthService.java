package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.identity.internal.config.OtpProperties;
import com.minutemart.quickcommerce.identity.internal.entity.Account;
import com.minutemart.quickcommerce.identity.internal.entity.OtpChallenge;
import com.minutemart.quickcommerce.identity.internal.entity.RegistrationToken;
import com.minutemart.quickcommerce.identity.internal.enums.OtpPurpose;
import com.minutemart.quickcommerce.identity.internal.exception.IdentityException;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRepository;
import com.minutemart.quickcommerce.identity.internal.repository.OtpChallengeRepository;
import com.minutemart.quickcommerce.identity.internal.repository.RegistrationTokenRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class OtpAuthService {

    private final TokenCryptoService tokenCryptoService;
    private final OtpProperties otpProperties;
    private final OtpChallengeRepository otpChallengeRepository;
    private final AccountRepository accountRepository;
    private final AccountRoleService accountRoleService;
    private final RegistrationTokenRepository registrationTokenRepository;
    private final AccountProvisioningService accountProvisioningService;
    private final SessionIssuanceService sessionIssuanceService;
    private final TransactionTemplate transactionTemplate;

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
                List<RoleName> roles = accountRoleService.findOrAssignCustomerRole(account.getId());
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

    private sealed interface VerifyOutcome {
        Invalid INVALID = new Invalid();

        record Invalid() implements VerifyOutcome {
        }

        record Authenticated(IssuedSessionResult session) implements VerifyOutcome {
        }

        record RegistrationRequired(String registrationToken, Instant expiresAt) implements VerifyOutcome {
        }
    }

    public sealed interface OtpVerifyResult {
        record Authenticated(IssuedSessionResult session) implements OtpVerifyResult {
        }

        record RegistrationRequired(String registrationToken, Instant expiresAt) implements OtpVerifyResult {
        }
    }
}
