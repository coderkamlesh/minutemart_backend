package com.minutemart.quickcommerce.delivery.internal.service;

import com.minutemart.quickcommerce.delivery.internal.dto.PickupProof;
import com.minutemart.quickcommerce.delivery.internal.enums.PickupErrorCode;
import com.minutemart.quickcommerce.delivery.internal.exception.PickupException;
import com.minutemart.quickcommerce.delivery.internal.repository.PickupRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PickupProofs {
    private final PickupRepository pickups;

    PickupProof issue(UUID assignmentId) {
        String proof = UUID.randomUUID().toString();
        Instant expiresAt = Instant.now().plus(5, ChronoUnit.MINUTES).truncatedTo(ChronoUnit.MICROS);
        pickups.replaceProof(assignmentId, ProofDigest.hash(proof), expiresAt);
        return new PickupProof(assignmentId, proof, expiresAt);
    }

    Instant matchingExpiry(UUID assignmentId, String proof) {
        return pickups.matchingExpiry(assignmentId, ProofDigest.hash(proof)).orElseThrow(() ->
                new PickupException(HttpStatus.FORBIDDEN, PickupErrorCode.PICKUP_PROOF_INVALID));
    }
}
