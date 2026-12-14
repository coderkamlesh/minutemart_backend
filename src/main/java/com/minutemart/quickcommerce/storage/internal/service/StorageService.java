package com.minutemart.quickcommerce.storage.internal.service;

import com.minutemart.quickcommerce.storage.api.StorageApi;
import com.minutemart.quickcommerce.storage.api.StorageObjectStatus;
import com.minutemart.quickcommerce.storage.api.StoredObjectContent;
import com.minutemart.quickcommerce.storage.api.StoredObjectSnapshot;
import com.minutemart.quickcommerce.storage.api.StoredObjectReference;
import com.minutemart.quickcommerce.storage.api.StoreObjectCommand;
import com.minutemart.quickcommerce.storage.internal.adapter.ObjectStorageAdapter;
import com.minutemart.quickcommerce.storage.internal.config.StorageProperties;
import com.minutemart.quickcommerce.storage.internal.enums.StorageBackend;
import com.minutemart.quickcommerce.storage.internal.entity.StorageObject;
import com.minutemart.quickcommerce.storage.internal.exception.StorageException;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestrates reservation, object I/O and state transitions. NOT_SUPPORTED
 * suspends any caller transaction for the whole call, so these methods never
 * run inside a caller transaction and hold no locks of their own during I/O;
 * the short state transitions run in their own transactions via
 * {@link StorageObjectTransactionService}. Suspension does not close the
 * caller's transaction: callers must still not hold locks across storage
 * calls, and must consume {@code open} streams promptly.
 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class StorageService implements StorageApi {

    private static final Logger log = LoggerFactory.getLogger(StorageService.class);

    private final StorageObjectTransactionService transactions;
    private final ObjectStorageAdapter adapter;
    private final StorageProperties properties;

    @Override
    public <T> T store(StoreObjectCommand command, InputStream content, Function<StoredObjectSnapshot, T> stage) {
        Objects.requireNonNull(command, "Store command is required.");
        Objects.requireNonNull(content, "Content stream is required.");
        var reservation = reserveWithRetry(command, Instant.now());
        T attachment = stage.apply(reservation.snapshot());
        upload(reservation, content);
        return attachment;
    }

    private void upload(StorageObjectTransactionService.Reservation reservation, InputStream content) {
        var snapshot = reservation.snapshot();
        if (snapshot.status() == StorageObjectStatus.READY) {
            return;
        }
        if (snapshot.status() != StorageObjectStatus.PENDING) {
            throw StorageException.invalidObjectState();
        }

        byte[] bytes = readBounded(content);
        String sha256 = sha256Hex(bytes);
        String bucket = reservation.bucket();
        StorageObjectTransactionService.AttemptClaim claim;
        try {
            claim = transactions.claimAttempt(
                    snapshot.id(), StorageObject.newObjectKey(), UUID.randomUUID(),
                    Instant.now().plus(properties.writeLease()), Instant.now());
        } catch (StorageException ex) {
            // The first writer may have completed after this replay read PENDING
            // but before it acquired the write-attempt lock.
            var completed = transactions.findSnapshot(snapshot.id())
                    .filter(current -> current.status() == StorageObjectStatus.READY);
            if (completed.isPresent()) { return; }
            throw ex;
        }
        // A superseded previous attempt, if any, was recorded durably by
        // claimAttempt; StorageCleanupService deletes its blob.

        try {
            adapter.put(bucket, claim.objectKey(), bytes, snapshot.contentType(), sha256);
            transactions.markReady(
                    claim.id(), claim.attemptToken(), bytes.length, sha256, Instant.now());
        } catch (RuntimeException ex) {
            try {
                if (transactions.failAttempt(claim.id(), claim.attemptToken(), Instant.now())) {
                    deleteQuietly(bucket, claim.objectKey());
                }
            } catch (RuntimeException recoveryFailure) {
                ex.addSuppressed(recoveryFailure);
            }
            throw ex;
        }
    }

    @Override
    public Optional<StoredObjectSnapshot> find(StoredObjectReference reference) {
        return transactions.findReservation(reference).map(StorageObjectTransactionService.Reservation::snapshot);
    }

    @Override
    public Optional<StoredObjectContent> open(StoredObjectReference reference) {
        return transactions.findReservation(reference)
                .filter(stored -> stored.snapshot().status() == StorageObjectStatus.READY)
                .map(stored -> {
                    var metadata = stored.snapshot();
                    return new StoredObjectContent(adapter.get(stored.bucket(), stored.objectKey()),
                            metadata.contentType(), metadata.sizeBytes(), metadata.sha256());
                });
    }

    @Override
    public boolean delete(StoredObjectReference reference) {
        if (transactions.findReservation(reference).isEmpty()) { return false; }
        UUID objectId = reference.objectId();
        Optional<StorageObjectTransactionService.StoredObjectRef> marked =
                transactions.markDeletePending(objectId, Instant.now());
        if (marked.isEmpty()) {
            return false;
        }
        var stored = marked.get();
        if (stored.status() == StorageObjectStatus.DELETED) {
            return true;
        }
        try {
            adapter.delete(stored.bucket(), stored.objectKey());
        } catch (StorageException ex) {
            log.warn("Immediate delete failed for stored object {}; cleanup will retry",
                    objectId, ex);
            return false;
        }
        transactions.markDeleted(objectId, Instant.now());
        return true;
    }

    private StorageObjectTransactionService.Reservation reserveWithRetry(
            StoreObjectCommand command, Instant now) {
        // Concurrent first-time requests race the read-then-insert; the loser
        // of the owner idempotency unique constraint retries once and observes
        // the winner's reservation. Other integrity violations propagate.
        try {
            return transactions.reserve(
                    command, bucketName(), now, now.plus(properties.pendingTtl()));
        } catch (DataIntegrityViolationException ex) {
            if (!isOwnerIdempotencyViolation(ex)) {
                throw ex;
            }
            return transactions.reserve(
                    command, bucketName(), Instant.now(), Instant.now().plus(properties.pendingTtl()));
        }
    }

    private static boolean isOwnerIdempotencyViolation(DataIntegrityViolationException ex) {
        Throwable cause = ex;
        while (cause != null) {
            if (cause instanceof org.hibernate.exception.ConstraintViolationException violation
                    && "uq_storage_storage_object_owner_idempotency"
                            .equals(violation.getConstraintName())) {
                return true;
            }
            cause = cause.getCause();
        }
        return false;
    }

    private void deleteQuietly(String bucket, String objectKey) {
        if (objectKey == null) {
            return;
        }
        try {
            adapter.delete(bucket, objectKey);
        } catch (StorageException ex) {
            log.warn("Compensating delete failed for object key {}; deferred to cleanup",
                    objectKey, ex);
        }
    }

    private String bucketName() {
        if (properties.backend() == StorageBackend.OCI) {
            return properties.oci().bucket();
        }
        return "minutemart";
    }

    private byte[] readBounded(InputStream content) {
        try {
            int limit = Math.toIntExact(properties.maxUploadBytes());
            byte[] bytes = content.readNBytes(limit + 1);
            if (bytes.length == 0) { throw StorageException.emptyContent(); }
            if (bytes.length > limit) { throw StorageException.payloadTooLarge(); }
            return bytes;
        } catch (IOException ex) {
            throw StorageException.operationFailed(ex);
        }
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            throw StorageException.operationFailed(ex);
        }
    }
}
