package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.internal.config.OtpProperties;
import com.minutemart.quickcommerce.identity.internal.entity.OtpChallenge;
import com.minutemart.quickcommerce.identity.internal.enums.IdentityErrorCode;
import com.minutemart.quickcommerce.identity.internal.exception.RateLimitExceededException;
import com.minutemart.quickcommerce.identity.internal.repository.OtpChallengeRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OtpRateLimiter {

    private static final Duration RATE_LIMIT_WINDOW = Duration.ofHours(1);

    private final OtpChallengeRepository otpChallengeRepository;
    private final OtpProperties otpProperties;

    void checkRequestAllowed(String destination, String purpose, String clientIp, Instant now) {
        Optional<OtpChallenge> latest = otpChallengeRepository
                .findTopByDestinationAndPurposeOrderByCreatedAtDesc(destination, purpose);
        if (latest.isPresent()) {
            Instant cooldownUntil = latest.get().getCreatedAt().plus(otpProperties.resendCooldown());
            if (now.isBefore(cooldownUntil)) {
                long retryAfter = Math.max(1L, Duration.between(now, cooldownUntil).toSeconds());
                throw new RateLimitExceededException(IdentityErrorCode.OTP_COOLDOWN_ACTIVE, retryAfter);
            }
        }

        Instant windowStart = now.minus(RATE_LIMIT_WINDOW);

        long recentCount = otpChallengeRepository.countByDestinationAndPurposeAndCreatedAtAfter(
                destination, purpose, windowStart);
        if (recentCount >= otpProperties.maxRequestsPerHour()) {
            throw new RateLimitExceededException(
                    IdentityErrorCode.OTP_RATE_LIMIT_EXCEEDED, otpProperties.resendCooldown().toSeconds());
        }

        if (clientIp != null && !clientIp.isBlank()) {
            long recentIpCount = otpChallengeRepository.countByRequestIpAndPurposeAndCreatedAtAfter(
                    clientIp.trim(), purpose, windowStart);
            if (recentIpCount >= otpProperties.maxRequestsPerIpPerHour()) {
                throw new RateLimitExceededException(
                        IdentityErrorCode.OTP_RATE_LIMIT_EXCEEDED, otpProperties.resendCooldown().toSeconds());
            }
        }
    }
}
