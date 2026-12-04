package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.internal.repository.OtpChallengeRepository;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OtpAttemptRecorder {

    private final OtpChallengeRepository otpChallengeRepository;

    public OtpAttemptRecorder(OtpChallengeRepository otpChallengeRepository) {
        this.otpChallengeRepository = otpChallengeRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailedAttempt(UUID challengeId) {
        otpChallengeRepository.findByIdForUpdate(challengeId)
                .ifPresent(challenge -> challenge.recordFailedAttempt());
    }
}
