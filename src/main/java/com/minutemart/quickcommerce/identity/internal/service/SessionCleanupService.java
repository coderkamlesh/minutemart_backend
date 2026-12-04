package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.internal.repository.RefreshTokenRepository;
import com.minutemart.quickcommerce.identity.internal.repository.RegistrationTokenRepository;
import com.minutemart.quickcommerce.identity.internal.repository.SessionRepository;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessionCleanupService {

    private static final Logger log = LoggerFactory.getLogger(SessionCleanupService.class);
    private static final Duration EXPIRED_SESSION_RETENTION = Duration.ofHours(24);
    private static final Duration EXPIRED_REGISTRATION_TOKEN_RETENTION = Duration.ofHours(1);

    private final RefreshTokenRepository refreshTokenRepository;
    private final SessionRepository sessionRepository;
    private final RegistrationTokenRepository registrationTokenRepository;

    public SessionCleanupService(
            RefreshTokenRepository refreshTokenRepository,
            SessionRepository sessionRepository,
            RegistrationTokenRepository registrationTokenRepository) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.sessionRepository = sessionRepository;
        this.registrationTokenRepository = registrationTokenRepository;
    }

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void purgeExpiredRecords() {
        Instant now = Instant.now();
        Instant sessionCutoff = now.minus(EXPIRED_SESSION_RETENTION);
        Instant registrationCutoff = now.minus(EXPIRED_REGISTRATION_TOKEN_RETENTION);

        int deletedRefreshTokens = refreshTokenRepository.deleteAllForExpiredSessions(sessionCutoff);
        int deletedSessions = sessionRepository.deleteAllExpiredBefore(sessionCutoff);
        int deletedRegistrationTokens = registrationTokenRepository.deleteAllExpiredBefore(registrationCutoff);

        if (deletedSessions > 0 || deletedRefreshTokens > 0 || deletedRegistrationTokens > 0) {
            log.info("Identity cleanup removed sessions={}, refreshTokens={}, registrationTokens={}",
                    deletedSessions, deletedRefreshTokens, deletedRegistrationTokens);
        }
    }
}
