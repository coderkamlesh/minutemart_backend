package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.identity.internal.entity.Account;
import com.minutemart.quickcommerce.identity.internal.entity.AccountRole;
import com.minutemart.quickcommerce.identity.internal.entity.RefreshToken;
import com.minutemart.quickcommerce.identity.internal.entity.Session;
import com.minutemart.quickcommerce.identity.internal.enums.RevocationReason;
import com.minutemart.quickcommerce.identity.internal.exception.IdentityException;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRepository;
import com.minutemart.quickcommerce.identity.internal.repository.AccountRoleRepository;
import com.minutemart.quickcommerce.identity.internal.repository.RefreshTokenRepository;
import com.minutemart.quickcommerce.identity.internal.repository.SessionRepository;
import com.minutemart.quickcommerce.identity.internal.web.RefreshCookieFactory;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class SessionLifecycleService {

    private static final Logger log = LoggerFactory.getLogger(SessionLifecycleService.class);

    private final SessionRepository sessionRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AccountRepository accountRepository;
    private final AccountRoleRepository accountRoleRepository;
    private final TokenCryptoService tokenCryptoService;
    private final AccessTokenService accessTokenService;
    private final RefreshCookieFactory refreshCookieFactory;
    private final TransactionTemplate transactionTemplate;

    public SessionLifecycleService(
            SessionRepository sessionRepository,
            RefreshTokenRepository refreshTokenRepository,
            AccountRepository accountRepository,
            AccountRoleRepository accountRoleRepository,
            TokenCryptoService tokenCryptoService,
            AccessTokenService accessTokenService,
            RefreshCookieFactory refreshCookieFactory,
            TransactionTemplate transactionTemplate) {
        this.sessionRepository = sessionRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.accountRepository = accountRepository;
        this.accountRoleRepository = accountRoleRepository;
        this.tokenCryptoService = tokenCryptoService;
        this.accessTokenService = accessTokenService;
        this.refreshCookieFactory = refreshCookieFactory;
        this.transactionTemplate = transactionTemplate;
    }

    public IssuedSessionResult refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw IdentityException.invalidRefreshToken();
        }
        String tokenHash = tokenCryptoService.hashOpaqueToken(rawRefreshToken);
        Instant now = Instant.now();

        RefreshOutcome outcome = transactionTemplate.execute(status -> {
            Optional<UUID> sessionIdOpt = refreshTokenRepository.findSessionIdByTokenHash(tokenHash);
            if (sessionIdOpt.isEmpty()) {
                return RefreshOutcome.INVALID;
            }

            // Acquire session lock before reading token state so concurrent refreshes serialize consistently.
            Optional<Session> lockedSession = sessionRepository.findByIdForUpdate(sessionIdOpt.get());
            if (lockedSession.isEmpty()) {
                return RefreshOutcome.INVALID;
            }
            Session session = lockedSession.get();

            Optional<RefreshToken> tokenOpt = refreshTokenRepository.findByTokenHash(tokenHash);
            if (tokenOpt.isEmpty()) {
                return RefreshOutcome.INVALID;
            }
            RefreshToken presentedToken = tokenOpt.get();

            if (session.isRevoked() || session.isExpired(now)) {
                return RefreshOutcome.INVALID;
            }

            if (presentedToken.isConsumed()) {
                log.warn("Refresh token replay detected for sessionId={}", session.getId());
                session.revoke(now, RevocationReason.REPLAY_DETECTED.name());
                return RefreshOutcome.INVALID;
            }

            if (!now.isBefore(presentedToken.getExpiresAt())) {
                return RefreshOutcome.INVALID;
            }

            Optional<Account> accountOpt = accountRepository.findById(session.getAccountId());
            if (accountOpt.isEmpty() || !accountOpt.get().isActive()) {
                session.revoke(now, RevocationReason.ACCOUNT_UNAVAILABLE.name());
                return RefreshOutcome.INVALID;
            }

            Duration remainingLifetime = Duration.between(now, session.getExpiresAt());
            if (remainingLifetime.compareTo(Duration.ofSeconds(1)) < 0) {
                return RefreshOutcome.INVALID;
            }

            Account account = accountOpt.get();
            String newRawToken = tokenCryptoService.generateOpaqueToken();
            String newTokenHash = tokenCryptoService.hashOpaqueToken(newRawToken);

            RefreshToken successor = refreshTokenRepository.save(
                    new RefreshToken(session.getId(), newTokenHash, now, session.getExpiresAt()));
            presentedToken.markConsumed(now, successor.getId());
            session.rotateRefreshTokenHash(newTokenHash);

            List<RoleName> roles = accountRoleRepository.findAllByAccountId(account.getId())
                    .stream()
                    .map(AccountRole::getRole)
                    .toList();
            if (roles.isEmpty()) {
                roles = List.of(RoleName.CUSTOMER);
            }

            String accessToken = accessTokenService.issue(account.getId(), session.getId(), roles, now);
            String setCookieHeader = refreshCookieFactory.create(newRawToken, remainingLifetime).toString();

            return new RefreshOutcome.Rotated(new IssuedSessionResult(
                    account.getId(),
                    accessToken,
                    accessTokenService.accessTokenTtlSeconds(),
                    setCookieHeader));
        });

        if (outcome instanceof RefreshOutcome.Rotated rotated) {
            return rotated.session();
        }
        throw IdentityException.invalidRefreshToken();
    }

    @Transactional
    public String logout(String rawRefreshToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            String tokenHash = tokenCryptoService.hashOpaqueToken(rawRefreshToken);
            refreshTokenRepository.findSessionIdByTokenHash(tokenHash)
                    .flatMap(sessionRepository::findByIdForUpdate)
                    .ifPresent(session -> session.revoke(Instant.now(), RevocationReason.LOGOUT.name()));
        }
        return refreshCookieFactory.clear().toString();
    }

    @Transactional
    public void logoutAll(UUID accountId) {
        Instant now = Instant.now();
        List<Session> activeSessions = sessionRepository.findActiveByAccountIdForUpdate(accountId);
        for (Session session : activeSessions) {
            session.revoke(now, RevocationReason.LOGOUT_ALL.name());
        }
    }

    private sealed interface RefreshOutcome {
        Invalid INVALID = new Invalid();

        record Invalid() implements RefreshOutcome {
        }

        record Rotated(IssuedSessionResult session) implements RefreshOutcome {
        }
    }
}
