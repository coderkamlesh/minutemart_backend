package com.minutemart.quickcommerce.storage.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.Duration;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * A superseded write-attempt key. Recorded durably when an attempt is
 * replaced, so cleanup can delete its blob even if the replacing writer
 * (or a compensating delete) failed.
 */
@Entity
@Table(name = "retired_object_attempt", schema = "storage")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RetiredObjectAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "object_id", nullable = false)
    private UUID objectId;

    @Column(name = "bucket", nullable = false, length = 255)
    private String bucket;

    @Column(name = "object_key", nullable = false, unique = true, length = 512)
    private String objectKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "next_check_at", nullable = false)
    private Instant nextCheckAt;

    public RetiredObjectAttempt(UUID objectId, String bucket, String objectKey, Instant now) {
        this.objectId = Objects.requireNonNull(objectId, "Object ID is required.");
        this.bucket = requireText(bucket, "Bucket");
        this.objectKey = requireText(objectKey, "Object key");
        this.createdAt = Objects.requireNonNull(now, "Timestamp is required.");
        this.nextCheckAt = now;
    }

    public boolean recordDeleteResult(Instant now, Duration delay, Duration retention, boolean deleted) {
        if (deleted && deletedAt == null) {
            deletedAt = Objects.requireNonNull(now, "Timestamp is required.");
        }
        // A final successful delete covers writes that arrived after the first delete.
        if (deleted && !now.isBefore(deletedAt.plus(retention))) {
            return true;
        }
        this.nextCheckAt = now.plus(delay);
        return false;
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field + " is required.");
        if (value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank.");
        }
        return value.trim();
    }
}
