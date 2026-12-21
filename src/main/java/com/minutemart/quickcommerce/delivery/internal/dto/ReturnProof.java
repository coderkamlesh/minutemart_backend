package com.minutemart.quickcommerce.delivery.internal.dto;

import java.time.Instant;
import java.util.UUID;

public record ReturnProof(UUID assignmentId, String proof, Instant expiresAt) {
    @Override
    public String toString() {
        return "ReturnProof[assignmentId=" + assignmentId + ", expiresAt=" + expiresAt + "]";
    }
}
