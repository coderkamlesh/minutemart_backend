package com.minutemart.quickcommerce.storage.internal.entity;

import com.minutemart.quickcommerce.storage.api.StorageObjectStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "storage_object", schema = "storage")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StorageObject {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "owner_module", nullable = false, length = 64)
    private String ownerModule;

    @Column(name = "owner_type", nullable = false, length = 64)
    private String ownerType;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "object_key", nullable = false, unique = true, length = 512)
    private String objectKey;

    @Column(name = "bucket", nullable = false, length = 255)
    private String bucket;

    @Column(name = "content_type", nullable = false, length = 128)
    private String contentType;

    @Column(name = "size_bytes")
    private Long sizeBytes;

    @Column(name = "sha256", length = 64)
    private String sha256;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private StorageObjectStatus status;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "request_fingerprint", nullable = false, length = 128)
    private String requestFingerprint;

    @Column(name = "attempt_token")
    private UUID attemptToken;

    @Column(name = "attempt_expires_at")
    private Instant attemptExpiresAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public StorageObject(
            String ownerModule,
            String ownerType,
            UUID ownerId,
            String objectKey,
            String bucket,
            String contentType,
            String idempotencyKey,
            String requestFingerprint,
            Instant expiresAt,
            Instant now) {
        this.ownerModule = requireText(ownerModule, "Owner module");
        this.ownerType = requireText(ownerType, "Owner type");
        this.ownerId = Objects.requireNonNull(ownerId, "Owner ID is required.");
        this.objectKey = requireText(objectKey, "Object key");
        this.bucket = requireText(bucket, "Bucket");
        this.contentType = requireText(contentType, "Content type");
        this.idempotencyKey = requireText(idempotencyKey, "Idempotency key");
        this.requestFingerprint = requireText(requestFingerprint, "Request fingerprint");
        this.expiresAt = Objects.requireNonNull(expiresAt, "Expiry is required.");
        this.status = StorageObjectStatus.PENDING;
        Objects.requireNonNull(now, "Timestamp is required.");
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void claimAttempt(
            String newObjectKey, UUID attemptToken, Instant attemptExpiresAt, Instant now) {
        if (status != StorageObjectStatus.PENDING) {
            throw new IllegalStateException("Only a PENDING object can claim a write attempt.");
        }
        this.objectKey = requireText(newObjectKey, "Object key");
        this.attemptToken = Objects.requireNonNull(attemptToken, "Attempt token is required.");
        this.attemptExpiresAt =
                Objects.requireNonNull(attemptExpiresAt, "Attempt expiry is required.");
        this.updatedAt = Objects.requireNonNull(now, "Timestamp is required.");
    }

    public boolean releaseFailedAttempt(UUID token, Instant now) {
        if (status != StorageObjectStatus.PENDING || token == null || !token.equals(attemptToken)) {
            return false;
        }
        attemptToken = null;
        attemptExpiresAt = null;
        updatedAt = Objects.requireNonNull(now, "Timestamp is required.");
        return true;
    }

    public void markReady(long sizeBytes, String sha256, UUID attemptToken, Instant now) {
        if (status != StorageObjectStatus.PENDING) {
            throw new IllegalStateException("Only a PENDING object can become READY.");
        }
        if (attemptToken == null || !attemptToken.equals(this.attemptToken)) {
            throw new IllegalStateException("Write attempt is no longer the active writer.");
        }
        if (sizeBytes <= 0) {
            throw new IllegalArgumentException("Size must be positive.");
        }
        this.sizeBytes = sizeBytes;
        this.sha256 = requireText(sha256, "SHA-256 checksum");
        this.status = StorageObjectStatus.READY;
        this.updatedAt = Objects.requireNonNull(now, "Timestamp is required.");
    }

    public void markDeletePending(Instant now) {
        if (status == StorageObjectStatus.DELETED) {
            return;
        }
        this.status = StorageObjectStatus.DELETE_PENDING;
        this.updatedAt = Objects.requireNonNull(now, "Timestamp is required.");
    }

    public void markDeleted(Instant now) {
        this.status = StorageObjectStatus.DELETED;
        this.updatedAt = Objects.requireNonNull(now, "Timestamp is required.");
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field + " is required.");
        if (value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank.");
        }
        return value.trim();
    }
}
