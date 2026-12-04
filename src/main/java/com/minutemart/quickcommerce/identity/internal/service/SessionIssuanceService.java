package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.identity.internal.config.SecurityProperties;
import com.minutemart.quickcommerce.identity.internal.entity.Account;
import com.minutemart.quickcommerce.identity.internal.entity.RefreshToken;
import com.minutemart.quickcommerce.identity.internal.entity.Session;
import com.minutemart.quickcommerce.identity.internal.repository.RefreshTokenRepository;
import com.minutemart.quickcommerce.identity.internal.repository.SessionRepository;
import com.minutemart.quickcommerce.identity.internal.web.RefreshCookieFactory;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class SessionIssuanceService {

    private final SessionRepository sessionRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final TokenCryptoService tokenCryptoService;
    private final AccessTokenService accessTokenService;
    private final RefreshCookieFactory refreshCookieFactory;
    private final Duration sessionLifetime;

    public SessionIssuanceService(
            SessionRepository sessionRepository,
            RefreshTokenRepository refreshTokenRepository,
            TokenCryptoService tokenCryptoService,
            AccessTokenService accessTokenService,
            RefreshCookieFactory refreshCookieFactory,
            SecurityProperties securityProperties) {
        this.sessionRepository = sessionRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.tokenCryptoService = tokenCryptoService;
        this.accessTokenService = accessTokenService;
        this.refreshCookieFactory = refreshCookieFactory;
        this.sessionLifetime = securityProperties.refreshCookie().maxAge();
    }

    public IssuedSessionResult issueNewSession(
            Account account, List<RoleName> roles, String deviceId, String ipAddress, Instant now) {
        String rawRefreshToken = tokenCryptoService.generateOpaqueToken();
        String refreshTokenHash = tokenCryptoService.hashOpaqueToken(rawRefreshToken);
        Instant sessionExpiresAt = now.plus(sessionLifetime);

        Session session = sessionRepository.save(
                new Session(account.getId(), refreshTokenHash, deviceId, ipAddress, sessionExpiresAt, now));
        refreshTokenRepository.save(new RefreshToken(session.getId(), refreshTokenHash, now, sessionExpiresAt));

        String accessToken = accessTokenService.issue(account.getId(), session.getId(), roles, now);
        String setCookieHeader = refreshCookieFactory.create(rawRefreshToken, sessionLifetime).toString();

        return new IssuedSessionResult(
                account.getId(),
                accessToken,
                accessTokenService.accessTokenTtlSeconds(),
                setCookieHeader);
    }
}
