package com.minutemart.quickcommerce.delivery.internal.dto;

import java.time.Instant;
import java.util.UUID;

public record DeliveryProof(UUID orderId, String proof, Instant expiresAt) {
    @Override
    public String toString() {
        return "DeliveryProof[redacted]";
    }
}
