package com.minutemart.quickcommerce.storage.internal.entity;

import com.minutemart.quickcommerce.storage.api.StorageObjectStatus;
import com.minutemart.quickcommerce.storage.api.StoreObjectCommand;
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
    private Instant reservationExpiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static StorageObject reserve(StoreObjectCommand command, String bucket, Instant expiresAt, Instant now) {
        var object = new StorageObject();
        object.ownerModule = command.ownerModule();
        object.ownerType = command.ownerType();
        object.ownerId = command.ownerId();
        object.objectKey = newObjectKey();
        object.bucket = requireText(bucket, "Bucket");
        object.contentType = command.contentType();
        object.idempotencyKey = command.idempotencyKey();
        object.requestFingerprint = command.requestFingerprint();
        object.reservationExpiresAt = Objects.requireNonNull(expiresAt, "Expiry is required.");
        object.status = StorageObjectStatus.PENDING;
        object.createdAt = Objects.requireNonNull(now, "Timestamp is required.");
        object.updatedAt = now;
        return object;
    }

    public static String newObjectKey() {
        return "objects/" + UUID.randomUUID();
    }

    public boolean reservationExpired(Instant now) {
        return status == StorageObjectStatus.PENDING && !reservationExpiresAt.isAfter(now);
    }

    public void claimAttempt(
            String newObjectKey, UUID attemptToken, Instant attemptExpiresAt, Instant now) {
        if (status != StorageObjectStatus.PENDING) {
            throw new IllegalStateException("Only a PENDING object can claim a write attempt.");
        }
        if (this.attemptToken != null && this.attemptExpiresAt.isAfter(now)) {
            throw new IllegalStateException("A writer still owns this attempt.");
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
        if (status == StorageObjectStatus.DELETED) { return; }
        if (status != StorageObjectStatus.DELETE_PENDING) {
            throw new IllegalStateException("Deletion must be requested first.");
        }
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
