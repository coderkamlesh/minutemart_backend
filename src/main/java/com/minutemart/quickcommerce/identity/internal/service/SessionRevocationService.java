package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.internal.entity.Session;
import com.minutemart.quickcommerce.identity.internal.enums.RevocationReason;
import com.minutemart.quickcommerce.identity.internal.repository.RefreshTokenRepository;
import com.minutemart.quickcommerce.identity.internal.repository.SessionRepository;
import com.minutemart.quickcommerce.identity.internal.web.RefreshCookieFactory;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SessionRevocationService {

    private final SessionRepository sessionRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final TokenCryptoService tokenCryptoService;
    private final RefreshCookieFactory refreshCookieFactory;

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
}
