package com.minutemart.quickcommerce.storage.api;

import java.util.Objects;
import java.util.UUID;
import lombok.Builder;

@Builder
public record StoreObjectCommand(
        String ownerModule,
        String ownerType,
        UUID ownerId,
        String contentType,
        String idempotencyKey,
        String requestFingerprint) {

    public StoreObjectCommand {
        ownerModule = requireText(ownerModule, "Owner module", 64);
        ownerType = requireText(ownerType, "Owner type", 64);
        Objects.requireNonNull(ownerId, "Owner ID is required.");
        contentType = requireText(contentType, "Content type", 128);
        idempotencyKey = requireText(idempotencyKey, "Idempotency key", 128);
        requestFingerprint = requireText(requestFingerprint, "Request fingerprint", 128);
    }

    private static String requireText(String value, String field, int maxLength) {
        Objects.requireNonNull(value, field + " is required.");
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(field + " must not be blank.");
        }
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException(
                    field + " must not exceed " + maxLength + " characters.");
        }
        return trimmed;
    }
}
