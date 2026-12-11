package com.minutemart.quickcommerce.storage.api;

import java.io.InputStream;
import java.util.Objects;

/**
 * Callers must close {@code content}.
 */
public record StoredObjectContent(
        InputStream content,
        String contentType,
        long sizeBytes,
        String sha256) {

    public StoredObjectContent {
        Objects.requireNonNull(content, "Content stream is required.");
        Objects.requireNonNull(contentType, "Content type is required.");
        Objects.requireNonNull(sha256, "SHA-256 checksum is required.");
        if (sizeBytes < 0) {
            throw new IllegalArgumentException("Size must not be negative.");
        }
    }
}
