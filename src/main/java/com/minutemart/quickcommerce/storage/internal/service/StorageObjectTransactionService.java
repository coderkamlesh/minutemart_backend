package com.minutemart.quickcommerce.storage.internal.service;

import com.minutemart.quickcommerce.storage.api.StorageObjectStatus;
import com.minutemart.quickcommerce.storage.api.StoredObjectSnapshot;
import com.minutemart.quickcommerce.storage.api.StoreObjectCommand;
import com.minutemart.quickcommerce.storage.api.StoredObjectReference;
import com.minutemart.quickcommerce.storage.internal.entity.RetiredObjectAttempt;
import com.minutemart.quickcommerce.storage.internal.entity.StorageObject;
import com.minutemart.quickcommerce.storage.internal.exception.StorageException;
import com.minutemart.quickcommerce.storage.internal.repository.RetiredObjectAttemptRepository;
import com.minutemart.quickcommerce.storage.internal.repository.StorageObjectRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Short module-local transactions for stored-object state. Object I/O never
 * runs inside these transactions. One reservation has at most one active
 * writer: a write attempt is claimed with a fencing token before any I/O.
 * Every locked or read load refreshes the entity, so state transitions are
 * always evaluated against the locked row, never a stale persistence-context
 * copy (relevant when OSIV keeps a context across orchestrator calls).
 */
@Service
@Transactional
public class StorageObjectTransactionService {

    private final StorageObjectRepository repository;
    private final RetiredObjectAttemptRepository retiredAttemptRepository;
    private final EntityManager entityManager;

    public StorageObjectTransactionService(
            StorageObjectRepository repository,
            RetiredObjectAttemptRepository retiredAttemptRepository,
            EntityManager entityManager) {
        this.repository = repository;
        this.retiredAttemptRepository = retiredAttemptRepository;
        this.entityManager = entityManager;
    }

    public record Reservation(
            UUID id,
            String bucket,
            StorageObjectStatus status,
            StoredObjectSnapshot snapshot) {
    }

    public record AttemptClaim(
            UUID id, String bucket, String objectKey, UUID attemptToken) {
    }

    public record ReadyObject(
            String bucket, String objectKey, String contentType, long sizeBytes, String sha256) {
    }

    public record StoredObjectRef(
            UUID id, String bucket, String objectKey, StorageObjectStatus status) {
    }

    public record RetiredRef(UUID id, String bucket, String objectKey) {
    }

    public Reservation reserve(
            StoreObjectCommand command, String bucket, Instant now, Instant expiresAt) {
        Optional<StorageObject> existing = repository
                .findByOwnerModuleAndOwnerTypeAndOwnerIdAndIdempotencyKey(
                        command.ownerModule(),
                        command.ownerType(),
                        command.ownerId(),
                        command.idempotencyKey());
        if (existing.isPresent()) {
            StorageObject found = existing.get();
            entityManager.refresh(found);
            if (!found.getRequestFingerprint().equals(command.requestFingerprint())) {
                throw StorageException.idempotencyConflict();
            }
            if (found.getStatus() == StorageObjectStatus.PENDING
                    && !found.getBucket().equals(bucket)) {
                throw StorageException.invalidObjectState();
            }
            return new Reservation(
                    found.getId(), found.getBucket(), found.getStatus(), toSnapshot(found));
        }

        StorageObject object = new StorageObject(
                command.ownerModule(),
                command.ownerType(),
                command.ownerId(),
                "objects/" + UUID.randomUUID(),
                bucket,
                command.contentType(),
                command.idempotencyKey(),
                command.requestFingerprint(),
                expiresAt,
                now);
        StorageObject saved = repository.saveAndFlush(object);
        return new Reservation(
                saved.getId(), saved.getBucket(), saved.getStatus(), toSnapshot(saved));
    }

    @Transactional(readOnly = true)
    public Optional<Reservation> findReservation(StoredObjectReference reference) {
        return repository.findById(reference.objectId()).map(object -> {
            entityManager.refresh(object);
            return object;
        }).filter(object -> object.getOwnerModule().equals(reference.ownerModule())
                && object.getOwnerType().equals(reference.ownerType())
                && object.getOwnerId().equals(reference.ownerId()))
                .map(object -> new Reservation(object.getId(), object.getBucket(), object.getStatus(), toSnapshot(object)));
    }

    /**
     * Claims the single active write attempt for a PENDING object. A previous
     * attempt whose lease has expired is replaced and recorded durably as a
     * retired attempt for cleanup.
     */
    public AttemptClaim claimAttempt(
            UUID objectId,
            String attemptObjectKey,
            UUID attemptToken,
            Instant attemptExpiresAt,
            Instant now) {
        StorageObject object = loadForUpdate(objectId);
        if (object.getStatus() != StorageObjectStatus.PENDING) {
            throw StorageException.invalidObjectState();
        }
        if (object.getAttemptToken() != null
                && object.getAttemptExpiresAt() != null
                && object.getAttemptExpiresAt().isAfter(now)) {
            throw StorageException.invalidObjectState();
        }
        String previousObjectKey = object.getObjectKey();
        boolean hadActiveAttempt = object.getAttemptToken() != null;
        object.claimAttempt(attemptObjectKey, attemptToken, attemptExpiresAt, now);
        StorageObject saved = repository.saveAndFlush(object);
        if (hadActiveAttempt && !previousObjectKey.equals(saved.getObjectKey())) {
            retiredAttemptRepository.saveAndFlush(new RetiredObjectAttempt(
                    saved.getId(), saved.getBucket(), previousObjectKey, now));
        }
        return new AttemptClaim(
                saved.getId(), saved.getBucket(), saved.getObjectKey(), attemptToken);
    }

    /** Returns whether the caller can safely delete its attempt key after a failed write. */
    public boolean failAttempt(UUID objectId, UUID attemptToken, Instant now) {
        StorageObject object = loadForUpdate(objectId);
        if (object.releaseFailedAttempt(attemptToken, now)) {
            retiredAttemptRepository.saveAndFlush(new RetiredObjectAttempt(
                    objectId, object.getBucket(), object.getObjectKey(), now));
            return true;
        }
        // A commit error can be ambiguous: never compensate a published write.
        return object.getStatus() != StorageObjectStatus.READY
                || !attemptToken.equals(object.getAttemptToken());
    }

    public StoredObjectSnapshot markReady(
            UUID objectId, UUID attemptToken, long sizeBytes, String sha256, Instant now) {
        StorageObject object = loadForUpdate(objectId);
        try {
            object.markReady(sizeBytes, sha256, attemptToken, now);
        } catch (IllegalStateException ex) {
            throw StorageException.invalidObjectState();
        }
        return toSnapshot(repository.saveAndFlush(object));
    }

    @Transactional(readOnly = true)
    public Optional<StoredObjectSnapshot> findSnapshot(UUID objectId) {
        return repository.findById(objectId)
                .map(object -> {
                    entityManager.refresh(object);
                    return toSnapshot(object);
                });
    }

    @Transactional(readOnly = true)
    public Optional<ReadyObject> findReady(UUID objectId) {
        return repository.findById(objectId)
                .map(object -> {
                    entityManager.refresh(object);
                    return object;
                })
                .filter(object -> object.getStatus() == StorageObjectStatus.READY)
                .filter(object -> object.getSizeBytes() != null && object.getSha256() != null)
                .map(object -> new ReadyObject(
                        object.getBucket(),
                        object.getObjectKey(),
                        object.getContentType(),
                        object.getSizeBytes(),
                        object.getSha256()));
    }

    public Optional<StoredObjectRef> markDeletePending(UUID objectId, Instant now) {
        Optional<StorageObject> found = findForUpdateRefreshed(objectId);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        StorageObject object = found.get();
        retireActiveAttempt(object, now);
        object.markDeletePending(now);
        StorageObject saved = repository.saveAndFlush(object);
        return Optional.of(toRef(saved));
    }

    public void markDeleted(UUID objectId, Instant now) {
        StorageObject object = loadForUpdate(objectId);
        object.markDeleted(now);
        repository.saveAndFlush(object);
    }

    /**
     * Atomically claims an expired PENDING object for deletion by moving it to
     * DELETE_PENDING under a row lock. A writer that commits READY first wins;
     * a writer that loses fails its fenced markReady and compensates its blob.
     */
    public Optional<StoredObjectRef> claimExpiredPending(UUID objectId, Instant now) {
        Optional<StorageObject> found = findForUpdateRefreshed(objectId);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        StorageObject object = found.get();
        if (object.getStatus() != StorageObjectStatus.PENDING
                || object.getExpiresAt().isAfter(now)) {
            return Optional.empty();
        }
        retireActiveAttempt(object, now);
        object.markDeletePending(now);
        return Optional.of(toRef(repository.saveAndFlush(object)));
    }

    /**
     * Advances the retry timestamp of a DELETE_PENDING object so a batch of
     * persistently failing rows cannot starve later rows.
     */
    public void rescheduleDeletePending(UUID objectId, Instant now) {
        findForUpdateRefreshed(objectId)
                .filter(object -> object.getStatus() == StorageObjectStatus.DELETE_PENDING)
                .ifPresent(object -> {
                    object.markDeletePending(now);
                    repository.saveAndFlush(object);
                });
    }

    @Transactional(readOnly = true)
    public List<UUID> findExpiredPendingIds(Instant cutoff, int limit) {
        return repository
                .findAllByStatusAndExpiresAtBeforeOrderByExpiresAtAsc(
                        StorageObjectStatus.PENDING, cutoff, PageRequest.of(0, limit))
                .stream()
                .map(StorageObject::getId)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StoredObjectRef> findDeletePending(int limit) {
        return repository
                .findAllByStatusOrderByUpdatedAtAsc(
                        StorageObjectStatus.DELETE_PENDING, PageRequest.of(0, limit))
                .stream()
                .map(StorageObjectTransactionService::toRef)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RetiredRef> findPendingRetiredAttempts(int limit) {
        return retiredAttemptRepository
                .findByNextCheckAtLessThanEqualOrderByNextCheckAtAsc(Instant.now(), PageRequest.of(0, limit))
                .stream()
                .map(attempt -> new RetiredRef(
                        attempt.getId(), attempt.getBucket(), attempt.getObjectKey()))
                .toList();
    }

    public void recordRetiredDelete(UUID attemptId, Instant now, Duration delay, Duration retention, boolean deleted) {
        retiredAttemptRepository.findById(attemptId)
                .ifPresent(attempt -> {
                    if (attempt.recordDeleteResult(now, delay, retention, deleted)) {
                        retiredAttemptRepository.delete(attempt);
                    } else {
                        retiredAttemptRepository.saveAndFlush(attempt);
                    }
                });
    }

    private void retireActiveAttempt(StorageObject object, Instant now) {
        if (object.getStatus() == StorageObjectStatus.PENDING && object.getAttemptToken() != null
                && retiredAttemptRepository.findByObjectKey(object.getObjectKey()).isEmpty()) {
            retiredAttemptRepository.saveAndFlush(new RetiredObjectAttempt(
                    object.getId(), object.getBucket(), object.getObjectKey(), now));
        }
    }

    private StorageObject loadForUpdate(UUID objectId) {
        return findForUpdateRefreshed(objectId)
                .orElseThrow(StorageException::objectNotFound);
    }

    private Optional<StorageObject> findForUpdateRefreshed(UUID objectId) {
        return repository.findByIdForUpdate(objectId)
                .map(object -> {
                    entityManager.refresh(object);
                    return object;
                });
    }

    private static StoredObjectRef toRef(StorageObject object) {
        return new StoredObjectRef(
                object.getId(), object.getBucket(), object.getObjectKey(), object.getStatus());
    }

    private static StoredObjectSnapshot toSnapshot(StorageObject object) {
        return new StoredObjectSnapshot(
                object.getId(),
                object.getStatus(),
                object.getContentType(),
                object.getSizeBytes(),
                object.getSha256());
    }
}
