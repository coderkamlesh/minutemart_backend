package com.minutemart.quickcommerce.delivery.internal.service;

import com.minutemart.quickcommerce.delivery.internal.dto.ReturnProof;
import com.minutemart.quickcommerce.delivery.internal.enums.ReturnErrorCode;
import com.minutemart.quickcommerce.delivery.internal.exception.ReturnException;
import com.minutemart.quickcommerce.delivery.internal.repository.ReturnProofRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ReturnProofs {
    private final ReturnProofRepository proofs;

    ReturnProof issue(UUID assignmentId) {
        String proof = UUID.randomUUID().toString();
        Instant expiresAt = Instant.now().plus(5, ChronoUnit.MINUTES).truncatedTo(ChronoUnit.MICROS);
        proofs.replaceProof(assignmentId, ProofDigest.hash(proof), expiresAt);
        return new ReturnProof(assignmentId, proof, expiresAt);
    }

    Instant matchingExpiry(UUID assignmentId, String proof) {
        return proofs.matchingExpiry(assignmentId, ProofDigest.hash(proof)).orElseThrow(() ->
                new ReturnException(HttpStatus.FORBIDDEN, ReturnErrorCode.RETURN_PROOF_INVALID));
    }
}
