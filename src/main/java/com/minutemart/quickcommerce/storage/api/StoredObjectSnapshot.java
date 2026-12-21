package com.minutemart.quickcommerce.storage.api;

import java.util.Objects;
import java.util.UUID;

/**
 * Size and checksum are null until the object reaches READY.
 */
public record StoredObjectSnapshot(
        UUID id,
        StorageObjectStatus status,
        String contentType,
        Long sizeBytes,
        String sha256) {

    public StoredObjectSnapshot {
        Objects.requireNonNull(id, "Stored object ID is required.");
        Objects.requireNonNull(status, "Stored object status is required.");
        Objects.requireNonNull(contentType, "Content type is required.");
    }
}
