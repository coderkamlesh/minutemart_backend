package com.minutemart.quickcommerce.storage.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.storage.api.StorageObjectStatus;
import com.minutemart.quickcommerce.storage.api.StoreObjectCommand;
import com.minutemart.quickcommerce.storage.api.StoredObjectReference;
import com.minutemart.quickcommerce.storage.api.StoredObjectSnapshot;
import com.minutemart.quickcommerce.storage.internal.adapter.FakeObjectStorageAdapter;
import com.minutemart.quickcommerce.storage.internal.config.StorageProperties;
import com.minutemart.quickcommerce.storage.internal.enums.StorageErrorCode;
import com.minutemart.quickcommerce.storage.internal.exception.StorageException;
import com.minutemart.quickcommerce.storage.internal.service.StorageObjectTransactionService.AttemptClaim;
import com.minutemart.quickcommerce.storage.internal.service.StorageObjectTransactionService.ReadyObject;
import com.minutemart.quickcommerce.storage.internal.service.StorageObjectTransactionService.Reservation;
import com.minutemart.quickcommerce.storage.internal.service.StorageObjectTransactionService.StoredObjectRef;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class StorageServiceTest {

    private static final String BUCKET = "fake";
    private static final String KEY = "objects/claimed-attempt";
    private static final String CONTENT_TYPE = "image/png";
    private static final byte[] CONTENT = {'a', 'b', 'c'};
    private static final String SHA256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
    private static final StorageProperties PROPERTIES = new StorageProperties(
            "fake", 3, Duration.ofHours(1), Duration.ofMinutes(10), Duration.ofMinutes(5), Duration.ofHours(1), null);

    private final UUID objectId = UUID.randomUUID();
    private final UUID ownerId = UUID.randomUUID();
    private final UUID token = UUID.randomUUID();
    private final StoreObjectCommand command =
            new StoreObjectCommand("catalog", "sku", ownerId, CONTENT_TYPE, "upload-1", "request-digest");
    private final StoredObjectReference reference = new StoredObjectReference(objectId, "catalog", "sku", ownerId);
    private final StoredObjectSnapshot pending =
            new StoredObjectSnapshot(objectId, StorageObjectStatus.PENDING, CONTENT_TYPE, null, null);
    private final StoredObjectSnapshot ready =
            new StoredObjectSnapshot(objectId, StorageObjectStatus.READY, CONTENT_TYPE, (long) CONTENT.length, SHA256);
    private final StorageObjectTransactionService transactions = mock(StorageObjectTransactionService.class);
    private final FakeObjectStorageAdapter adapter = new FakeObjectStorageAdapter();
    private final StorageService service = new StorageService(transactions, adapter, PROPERTIES);

    @Test
    void reservesWithoutUploadingThenVerifiesAndOpensReadyBytes() throws IOException {
        var storedReservation = new AtomicReference<>(reservation(pending));
        when(transactions.reserve(eq(command), eq(BUCKET), any(), any())).thenReturn(reservation(pending));
        when(transactions.findReservation(reference)).thenAnswer(invocation -> Optional.of(storedReservation.get()));
        givenClaim();
        when(transactions.markReady(eq(objectId), eq(token), eq((long) CONTENT.length), eq(SHA256), any()))
                .thenAnswer(invocation -> {
                    var stored = adapter.head(BUCKET, KEY).orElseThrow();
                    assertThat(stored.contentType()).isEqualTo(CONTENT_TYPE);
                    assertThat(stored.sizeBytes()).isEqualTo(CONTENT.length);
                    storedReservation.set(reservation(ready));
                    return ready;
                });
        when(transactions.findReady(objectId)).thenReturn(
                Optional.of(new ReadyObject(BUCKET, KEY, CONTENT_TYPE, CONTENT.length, SHA256)));

        assertThat(service.reserve(command)).isEqualTo(pending);
        assertThat(adapter.head(BUCKET, KEY)).isEmpty();
        verify(transactions, never()).claimAttempt(any(), any(), any(), any(), any());

        assertThat(service.uploadReserved(reference, new ByteArrayInputStream(CONTENT))).isEqualTo(ready);
        assertThat(service.find(reference).orElseThrow()).isEqualTo(ready);
        var result = service.openReady(reference).orElseThrow();
        try (var stream = result.content()) {
            assertThat(new String(stream.readAllBytes(), StandardCharsets.US_ASCII)).isEqualTo("abc");
        }
        assertThat(result.contentType()).isEqualTo(CONTENT_TYPE);
        assertThat(result.sizeBytes()).isEqualTo(CONTENT.length);
        assertThat(result.sha256()).isEqualTo(SHA256);
    }

    @Test
    void readyReplayDoesNotReadCloseOrReuploadTheSuppliedStream() {
        when(transactions.reserve(eq(command), eq(BUCKET), any(), any())).thenReturn(reservation(ready));
        when(transactions.findReservation(reference)).thenReturn(Optional.of(reservation(ready)));

        assertThat(service.store(command, unreadableStream())).isEqualTo(ready);
        assertThat(service.uploadReserved(reference, unreadableStream())).isEqualTo(ready);

        verify(transactions, never()).claimAttempt(any(), any(), any(), any(), any());
    }

    @Test
    void pendingReplayReturnsWinnerSnapshotWhenTheOtherWriterFinishesBeforeClaim() {
        when(transactions.reserve(eq(command), eq(BUCKET), any(), any())).thenReturn(reservation(pending));
        when(transactions.claimAttempt(eq(objectId), any(), any(), any(), any()))
                .thenThrow(StorageException.invalidObjectState());
        when(transactions.findSnapshot(objectId)).thenReturn(Optional.of(ready));
        adapter.put(BUCKET, KEY, CONTENT, CONTENT_TYPE);

        assertThat(service.store(command, new ByteArrayInputStream(CONTENT))).isEqualTo(ready);

        verify(transactions, never()).markReady(any(), any(), any(Long.class), any(), any());
        assertThat(adapter.head(BUCKET, KEY)).isPresent();
    }

    @Test
    void rejectedClaimStillFailsIfTheOtherWriterHasNotPublishedReady() {
        when(transactions.findReservation(reference)).thenReturn(Optional.of(reservation(pending)));
        when(transactions.claimAttempt(eq(objectId), any(), any(), any(), any()))
                .thenThrow(StorageException.invalidObjectState());
        when(transactions.findSnapshot(objectId)).thenReturn(Optional.of(pending));

        assertUploadError(CONTENT, StorageErrorCode.INVALID_OBJECT_STATE);
        verify(transactions, never()).markReady(any(), any(), any(Long.class), any(), any());
    }

    @Test
    void rejectsEmptyOrOversizeContentBeforeClaimingAnAttempt() {
        when(transactions.findReservation(reference)).thenReturn(Optional.of(reservation(pending)));

        assertUploadError(new byte[0], StorageErrorCode.EMPTY_CONTENT);
        assertUploadError(new byte[CONTENT.length + 1], StorageErrorCode.PAYLOAD_TOO_LARGE);

        verify(transactions, never()).claimAttempt(any(), any(), any(), any(), any());
        assertThat(adapter.head(BUCKET, KEY)).isEmpty();
    }

    @Test
    void removesAttemptBlobAndDoesNotPublishReadyWhenPutFailsAfterWriting() {
        var partialWriteAdapter = new FakeObjectStorageAdapter() {
            @Override
            public void put(String bucket, String key, byte[] bytes, String contentType) {
                super.put(bucket, key, bytes, contentType);
                throw StorageException.operationFailed(new IOException("Remote upload failed after writing"));
            }
        };
        var failingService = new StorageService(transactions, partialWriteAdapter, PROPERTIES);
        when(transactions.findReservation(reference)).thenReturn(Optional.of(reservation(pending)));
        givenClaim();

        assertThatThrownBy(() -> failingService.uploadReserved(reference, new ByteArrayInputStream(CONTENT)))
                .isInstanceOf(StorageException.class)
                .satisfies(ex -> assertThat(((StorageException) ex).getCode())
                        .isEqualTo(StorageErrorCode.STORAGE_OPERATION_FAILED));

        assertThat(partialWriteAdapter.head(BUCKET, KEY)).isEmpty();
        verify(transactions, never()).markReady(any(), any(), any(Long.class), any(), any());
    }

    @Test
    void removesAttemptBlobAndDoesNotPublishReadyWhenRemoteLengthMismatches() {
        var truncatingAdapter = new FakeObjectStorageAdapter() {
            @Override
            public void put(String bucket, String key, byte[] bytes, String contentType) {
                super.put(bucket, key, new byte[] {bytes[0]}, contentType);
            }
        };
        var truncatingService = new StorageService(transactions, truncatingAdapter, PROPERTIES);
        when(transactions.findReservation(reference)).thenReturn(Optional.of(reservation(pending)));
        givenClaim();

        assertThatThrownBy(() -> truncatingService.uploadReserved(reference, new ByteArrayInputStream(CONTENT)))
                .isInstanceOf(StorageException.class)
                .satisfies(ex -> assertThat(((StorageException) ex).getCode())
                        .isEqualTo(StorageErrorCode.STORAGE_OPERATION_FAILED));

        assertThat(truncatingAdapter.head(BUCKET, KEY)).isEmpty();
        verify(transactions, never()).markReady(any(), any(), any(Long.class), any(), any());
    }

    @Test
    void removesAttemptBlobIfTheReadyTransitionLosesItsFence() {
        when(transactions.findReservation(reference)).thenReturn(Optional.of(reservation(pending)));
        givenClaim();
        when(transactions.markReady(eq(objectId), eq(token), eq((long) CONTENT.length), eq(SHA256), any()))
                .thenThrow(StorageException.invalidObjectState());

        assertUploadError(CONTENT, StorageErrorCode.INVALID_OBJECT_STATE);

        assertThat(adapter.head(BUCKET, KEY)).isEmpty();
    }

    @Test
    void wrongOwnerCannotFindReadUploadExpireOrDeleteEvenWithTheObjectId() {
        var wrongOwner = new StoredObjectReference(objectId, "catalog", "sku", UUID.randomUUID());
        when(transactions.findReservation(wrongOwner)).thenReturn(Optional.empty());
        adapter.put(BUCKET, KEY, CONTENT, CONTENT_TYPE);

        assertThat(service.find(wrongOwner)).isEmpty();
        assertThat(service.openReady(wrongOwner)).isEmpty();
        assertThat(service.expirePending(wrongOwner)).isFalse();
        assertThat(service.requestDelete(wrongOwner)).isFalse();
        assertThatThrownBy(() -> service.uploadReserved(wrongOwner, unreadableStream()))
                .isInstanceOf(StorageException.class)
                .satisfies(ex -> assertThat(((StorageException) ex).getCode())
                        .isEqualTo(StorageErrorCode.OBJECT_NOT_FOUND));

        verify(transactions, never()).findReady(any());
        verify(transactions, never()).claimAttempt(any(), any(), any(), any(), any());
        verify(transactions, never()).claimExpiredPending(any(), any());
        verify(transactions, never()).markDeletePending(any(), any());
        assertThat(adapter.head(BUCKET, KEY)).isPresent();
    }

    @Test
    void scopedExpiryClaimsAnExpiredReservationWithoutDeletingBytesItself() {
        when(transactions.findReservation(reference)).thenReturn(Optional.of(reservation(pending)));
        var claimed = new StoredObjectRef(objectId, BUCKET, KEY, StorageObjectStatus.DELETE_PENDING);
        when(transactions.claimExpiredPending(eq(objectId), any())).thenReturn(Optional.of(claimed));
        adapter.put(BUCKET, KEY, CONTENT, CONTENT_TYPE);

        assertThat(service.expirePending(reference)).isTrue();

        assertThat(adapter.head(BUCKET, KEY)).isPresent();
        verify(transactions, never()).markDeleted(any(), any());
    }

    @Test
    void failedImmediateDeleteStaysPendingAndCleanupRetriesIt() {
        var retryingAdapter = new FakeObjectStorageAdapter() {
            private boolean firstDelete = true;

            @Override
            public void delete(String bucket, String key) {
                if (firstDelete) {
                    firstDelete = false;
                    throw StorageException.operationFailed(new IOException("Remote delete failed"));
                }
                super.delete(bucket, key);
            }
        };
        var retryingService = new StorageService(transactions, retryingAdapter, PROPERTIES);
        var cleanup = new StorageCleanupService(transactions, retryingAdapter, PROPERTIES);
        var deletePending = new StoredObjectRef(objectId, BUCKET, KEY, StorageObjectStatus.DELETE_PENDING);
        retryingAdapter.put(BUCKET, KEY, CONTENT, CONTENT_TYPE);
        when(transactions.findReservation(reference)).thenReturn(Optional.of(reservation(ready)));
        when(transactions.markDeletePending(eq(objectId), any())).thenReturn(Optional.of(deletePending));
        when(transactions.findDeletePending(any(Integer.class))).thenReturn(List.of(deletePending));

        assertThat(retryingService.requestDelete(reference)).isFalse();
        assertThat(retryingAdapter.head(BUCKET, KEY)).isPresent();
        verify(transactions, never()).markDeleted(any(), any());

        cleanup.cleanupOnce();

        assertThat(retryingAdapter.head(BUCKET, KEY)).isEmpty();
        verify(transactions).markDeleted(eq(objectId), any());
    }

    private void givenClaim() {
        when(transactions.failAttempt(eq(objectId), eq(token), any())).thenReturn(true);
        when(transactions.claimAttempt(eq(objectId), any(), any(), any(), any()))
                .thenReturn(new AttemptClaim(objectId, BUCKET, KEY, token));
    }

    private Reservation reservation(StoredObjectSnapshot snapshot) {
        return new Reservation(objectId, BUCKET, snapshot.status(), snapshot);
    }

    private void assertUploadError(byte[] bytes, StorageErrorCode code) {
        assertThatThrownBy(() -> service.uploadReserved(reference, new ByteArrayInputStream(bytes)))
                .isInstanceOf(StorageException.class)
                .satisfies(ex -> assertThat(((StorageException) ex).getCode()).isEqualTo(code));
    }

    private static InputStream unreadableStream() {
        return new InputStream() {
            @Override
            public int read() {
                throw new AssertionError("The caller's stream must not be read");
            }

            @Override
            public void close() {
                throw new AssertionError("The caller's stream must not be closed");
            }
        };
    }
}
