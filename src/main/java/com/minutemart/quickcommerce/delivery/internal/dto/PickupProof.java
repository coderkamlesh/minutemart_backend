package com.minutemart.quickcommerce.delivery.internal.dto;

import java.time.Instant;
import java.util.UUID;

public record PickupProof(UUID assignmentId, String proof, Instant expiresAt) {
    @Override
    public String toString() {
        return "PickupProof[assignmentId=" + assignmentId + ", expiresAt=" + expiresAt + "]";
    }
}
