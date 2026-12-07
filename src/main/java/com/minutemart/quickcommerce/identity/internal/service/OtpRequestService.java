package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.internal.config.OtpProperties;
import com.minutemart.quickcommerce.identity.internal.entity.OtpChallenge;
import com.minutemart.quickcommerce.identity.internal.enums.OtpPurpose;
import com.minutemart.quickcommerce.identity.internal.exception.IdentityException;
import com.minutemart.quickcommerce.identity.internal.repository.OtpChallengeRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class OtpRequestService {

    private static final Logger log = LoggerFactory.getLogger(OtpRequestService.class);

    private final TokenCryptoService tokenCryptoService;
    private final OtpSender otpSender;
    private final OtpProperties otpProperties;
    private final OtpChallengeRepository otpChallengeRepository;
    private final OtpRateLimiter otpRateLimiter;
    private final TransactionTemplate transactionTemplate;

    public OtpRequestResult requestOtp(String mobileNumber) {
        return requestOtp(mobileNumber, null);
    }

    public OtpRequestResult requestOtp(String mobileNumber, String clientIp) {
        String purpose = OtpPurpose.CONSUMER_AUTH.name();
        Instant now = Instant.now();

        CreatedChallenge created = transactionTemplate.execute(status -> {
            otpRateLimiter.checkRequestAllowed(mobileNumber, purpose, clientIp, now);

            String rawOtp = resolveOtp(mobileNumber);
            String codeHash = tokenCryptoService.hashOtp(mobileNumber, rawOtp);
            Instant expiresAt = now.plus(otpProperties.ttl());
            OtpChallenge saved = otpChallengeRepository.save(
                    new OtpChallenge(mobileNumber, codeHash, purpose, expiresAt, now, clientIp));
            return new CreatedChallenge(saved.getId(), rawOtp, expiresAt);
        });

        if (created == null) {
            throw IdentityException.otpDeliveryFailed();
        }

        try {
            otpSender.send(mobileNumber, created.rawOtp());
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

    private String resolveOtp(String mobileNumber) {
        String fixedOtp = otpProperties.fixedOtps().get(mobileNumber);
        return fixedOtp != null ? fixedOtp : tokenCryptoService.generateNumericOtp();
    }

    private record CreatedChallenge(UUID challengeId, String rawOtp, Instant expiresAt) {
    }

    public record OtpRequestResult(UUID challengeId, Instant expiresAt, long retryAfterSeconds) {
    }
}
