package com.minutemart.quickcommerce.storage.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.storage.api.StorageObjectStatus;
import com.minutemart.quickcommerce.storage.api.StoreObjectCommand;
import com.minutemart.quickcommerce.storage.api.StoredObjectReference;
import com.minutemart.quickcommerce.storage.internal.entity.RetiredObjectAttempt;
import com.minutemart.quickcommerce.storage.internal.entity.StorageObject;
import com.minutemart.quickcommerce.storage.internal.enums.StorageErrorCode;
import com.minutemart.quickcommerce.storage.internal.exception.StorageException;
import com.minutemart.quickcommerce.storage.internal.repository.RetiredObjectAttemptRepository;
import com.minutemart.quickcommerce.storage.internal.repository.StorageObjectRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class StorageObjectTransactionServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-15T12:00:00Z");
    private static final Instant EXPIRES_AT = NOW.plusSeconds(600);
    private static final String MODULE = "catalog";
    private static final String TYPE = "sku";
    private static final String BUCKET = "fake";
    private static final String CONTENT_TYPE = "image/png";
    private static final String IDEMPOTENCY_KEY = "upload-1";
    private static final String FINGERPRINT = "request-digest";
    private static final String SHA256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    private final UUID objectId = UUID.randomUUID();
    private final UUID ownerId = UUID.randomUUID();
    private final StorageObjectRepository repository = mock(StorageObjectRepository.class);
    private final RetiredObjectAttemptRepository retiredRepository = mock(RetiredObjectAttemptRepository.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final StorageObjectTransactionService transactions =
            new StorageObjectTransactionService(repository, retiredRepository, entityManager);

    @Test
    void returnsReservationOnlyForTheExactOwnerScope() {
        var object = pendingObject();
        when(repository.findById(objectId)).thenReturn(Optional.of(object));

        var matching = transactions.findReservation(reference(MODULE, TYPE, ownerId)).orElseThrow();
        assertThat(matching.snapshot().id()).isEqualTo(objectId);
        assertThat(matching.snapshot().status()).isEqualTo(StorageObjectStatus.PENDING);
        assertThat(matching.snapshot().contentType()).isEqualTo(CONTENT_TYPE);
        verify(entityManager).refresh(object);

        assertThat(transactions.findReservation(reference("customer", TYPE, ownerId))).isEmpty();
        assertThat(transactions.findReservation(reference(MODULE, "brand", ownerId))).isEmpty();
        assertThat(transactions.findReservation(reference(MODULE, TYPE, UUID.randomUUID()))).isEmpty();
    }

    @Test
    void sameFingerprintReusesReservationButChangedFingerprintConflicts() {
        var object = pendingObject();
        when(repository.findByOwnerModuleAndOwnerTypeAndOwnerIdAndIdempotencyKey(
                MODULE, TYPE, ownerId, IDEMPOTENCY_KEY)).thenReturn(Optional.of(object));

        var replay = transactions.reserve(command(FINGERPRINT), BUCKET, NOW, EXPIRES_AT);

        assertThat(replay.id()).isEqualTo(objectId);
        assertThat(replay.status()).isEqualTo(StorageObjectStatus.PENDING);
        assertThatThrownBy(() -> transactions.reserve(command("different-digest"), BUCKET, NOW, EXPIRES_AT))
                .isInstanceOf(StorageException.class)
                .satisfies(ex -> assertThat(((StorageException) ex).getCode())
                        .isEqualTo(StorageErrorCode.IDEMPOTENCY_CONFLICT));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void liveLeaseRejectsSecondWriterWithoutChangingTheActiveAttempt() {
        var object = pendingObject();
        UUID token = UUID.randomUUID();
        object.claimAttempt("objects/first", token, NOW.plusSeconds(30), NOW);
        when(repository.findByIdForUpdate(objectId)).thenReturn(Optional.of(object));

        assertThatThrownBy(() -> transactions.claimAttempt(
                objectId, "objects/second", UUID.randomUUID(), NOW.plusSeconds(60), NOW.plusSeconds(29)))
                .isInstanceOf(StorageException.class)
                .satisfies(ex -> assertThat(((StorageException) ex).getCode())
                        .isEqualTo(StorageErrorCode.INVALID_OBJECT_STATE));

        assertThat(object.getObjectKey()).isEqualTo("objects/first");
        assertThat(object.getAttemptToken()).isEqualTo(token);
        verify(repository, never()).saveAndFlush(any());
        verify(retiredRepository, never()).saveAndFlush(any());
    }

    @Test
    void failedAttemptAllowsImmediateRetryAndLateFailureCannotReleaseTheNewLease() {
        var object = pendingObject();
        UUID failed = UUID.randomUUID();
        UUID retry = UUID.randomUUID();
        object.claimAttempt("objects/failed", failed, NOW.plusSeconds(30), NOW);
        when(repository.findByIdForUpdate(objectId)).thenReturn(Optional.of(object));
        when(repository.saveAndFlush(object)).thenReturn(object);

        assertThat(transactions.failAttempt(objectId, failed, NOW)).isTrue();
        assertThat(object.getAttemptToken()).isNull();
        assertThat(object.getAttemptExpiresAt()).isNull();
        transactions.claimAttempt(objectId, "objects/retry", retry, NOW.plusSeconds(30), NOW);
        transactions.failAttempt(objectId, failed, NOW);

        assertThat(object.getAttemptToken()).isEqualTo(retry);
        assertThat(transactions.markReady(objectId, retry, 3, SHA256, NOW).status())
                .isEqualTo(StorageObjectStatus.READY);
        assertThat(transactions.failAttempt(objectId, retry, NOW)).isFalse();
        var retired = ArgumentCaptor.forClass(RetiredObjectAttempt.class);
        verify(retiredRepository).saveAndFlush(retired.capture());
        assertThat(retired.getValue().getObjectKey()).isEqualTo("objects/failed");
    }

    @Test
    void expiredLeaseIsRetiredAndOnlyReplacementTokenCanPublishReady() {
        var object = pendingObject();
        UUID staleToken = UUID.randomUUID();
        UUID currentToken = UUID.randomUUID();
        Instant leaseExpiry = NOW.plusSeconds(30);
        object.claimAttempt("objects/first", staleToken, leaseExpiry, NOW);
        when(repository.findByIdForUpdate(objectId)).thenReturn(Optional.of(object));
        when(repository.saveAndFlush(object)).thenReturn(object);

        var claim = transactions.claimAttempt(
                objectId, "objects/second", currentToken, NOW.plusSeconds(60), leaseExpiry);

        assertThat(claim.objectKey()).isEqualTo("objects/second");
        assertThat(claim.attemptToken()).isEqualTo(currentToken);
        var retired = ArgumentCaptor.forClass(RetiredObjectAttempt.class);
        verify(retiredRepository).saveAndFlush(retired.capture());
        assertThat(retired.getValue().getObjectId()).isEqualTo(objectId);
        assertThat(retired.getValue().getBucket()).isEqualTo(BUCKET);
        assertThat(retired.getValue().getObjectKey()).isEqualTo("objects/first");
        assertThat(retired.getValue().getNextCheckAt()).isEqualTo(leaseExpiry);

        assertThatThrownBy(() -> transactions.markReady(objectId, staleToken, 3, SHA256, leaseExpiry))
                .isInstanceOf(StorageException.class)
                .satisfies(ex -> assertThat(((StorageException) ex).getCode())
                        .isEqualTo(StorageErrorCode.INVALID_OBJECT_STATE));
        assertThat(object.getStatus()).isEqualTo(StorageObjectStatus.PENDING);
        assertThat(object.getSha256()).isNull();

        var ready = transactions.markReady(objectId, currentToken, 3, SHA256, leaseExpiry);
        assertThat(ready.status()).isEqualTo(StorageObjectStatus.READY);
        assertThat(ready.sizeBytes()).isEqualTo(3L);
        assertThat(ready.sha256()).isEqualTo(SHA256);
    }

    @Test
    void cleanupClaimRetiresTheActiveKeyAndBlocksLatePublication() {
        var object = pendingObject();
        UUID token = UUID.randomUUID();
        object.claimAttempt("objects/in-flight", token, EXPIRES_AT.plusSeconds(30), NOW);
        when(repository.findByIdForUpdate(objectId)).thenReturn(Optional.of(object));
        when(repository.saveAndFlush(object)).thenReturn(object);
        when(retiredRepository.findByObjectKey("objects/in-flight")).thenReturn(Optional.empty());

        assertThat(transactions.claimExpiredPending(objectId, EXPIRES_AT.minusSeconds(1))).isEmpty();
        var delete = transactions.claimExpiredPending(objectId, EXPIRES_AT).orElseThrow();

        assertThat(delete.status()).isEqualTo(StorageObjectStatus.DELETE_PENDING);
        assertThat(delete.objectKey()).isEqualTo("objects/in-flight");
        var retired = ArgumentCaptor.forClass(RetiredObjectAttempt.class);
        verify(retiredRepository).saveAndFlush(retired.capture());
        assertThat(retired.getValue().getObjectKey()).isEqualTo(delete.objectKey());
        assertThatThrownBy(() -> transactions.markReady(objectId, token, 3, SHA256, EXPIRES_AT))
                .isInstanceOf(StorageException.class)
                .satisfies(ex -> assertThat(((StorageException) ex).getCode())
                        .isEqualTo(StorageErrorCode.INVALID_OBJECT_STATE));

        transactions.markDeleted(objectId, EXPIRES_AT.plusSeconds(1));
        assertThat(object.getStatus()).isEqualTo(StorageObjectStatus.DELETED);
        assertThat(transactions.claimExpiredPending(objectId, EXPIRES_AT.plusSeconds(2))).isEmpty();
    }

    @Test
    void readyWriterWinsEvenAfterTheReservationExpiry() {
        var object = readyObject();
        when(repository.findByIdForUpdate(objectId)).thenReturn(Optional.of(object));

        assertThat(transactions.claimExpiredPending(objectId, EXPIRES_AT.plusSeconds(1))).isEmpty();

        assertThat(object.getStatus()).isEqualTo(StorageObjectStatus.READY);
        verify(repository, never()).saveAndFlush(any());
        verify(retiredRepository, never()).saveAndFlush(any());
    }

    @Test
    void normalReadyDeletionDoesNotRetireTheCompletedAttempt() {
        var object = readyObject();
        when(repository.findByIdForUpdate(objectId)).thenReturn(Optional.of(object));
        when(repository.saveAndFlush(object)).thenReturn(object);

        var marked = transactions.markDeletePending(objectId, NOW.plusSeconds(2)).orElseThrow();

        assertThat(marked.status()).isEqualTo(StorageObjectStatus.DELETE_PENDING);
        assertThat(marked.objectKey()).isEqualTo("objects/winner");
        verify(retiredRepository, never()).findByObjectKey(any());
        verify(retiredRepository, never()).saveAndFlush(any());
    }

    private StorageObject readyObject() {
        var object = pendingObject();
        UUID completedToken = UUID.randomUUID();
        object.claimAttempt("objects/winner", completedToken, NOW.plusSeconds(30), NOW);
        object.markReady(3, SHA256, completedToken, NOW.plusSeconds(1));
        return object;
    }

    private StorageObject pendingObject() {
        var object = new StorageObject(
                MODULE, TYPE, ownerId, "objects/reservation", BUCKET, CONTENT_TYPE,
                IDEMPOTENCY_KEY, FINGERPRINT, EXPIRES_AT, NOW);
        ReflectionTestUtils.setField(object, "id", objectId);
        return object;
    }

    private StoredObjectReference reference(String module, String type, UUID scopeId) {
        return new StoredObjectReference(objectId, module, type, scopeId);
    }

    private StoreObjectCommand command(String fingerprint) {
        return new StoreObjectCommand(MODULE, TYPE, ownerId, CONTENT_TYPE, IDEMPOTENCY_KEY, fingerprint);
    }
}
