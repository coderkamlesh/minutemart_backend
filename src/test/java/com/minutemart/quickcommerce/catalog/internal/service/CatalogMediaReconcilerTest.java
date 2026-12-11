package com.minutemart.quickcommerce.catalog.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.catalog.internal.entity.MediaAttachment;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaAttachmentState;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaOwnerType;
import com.minutemart.quickcommerce.storage.api.StorageApi;
import com.minutemart.quickcommerce.storage.api.StorageObjectStatus;
import com.minutemart.quickcommerce.storage.api.StoredObjectReference;
import com.minutemart.quickcommerce.storage.api.StoredObjectSnapshot;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class CatalogMediaReconcilerTest {

    private static final String PNG = "image/png";
    private static final String SHA256 = "a".repeat(64);

    private final CatalogMediaTransactions transactions = mock(CatalogMediaTransactions.class);
    private final StorageApi storage = mock(StorageApi.class);
    private final CatalogMediaReconciler reconciler = new CatalogMediaReconciler(transactions, storage);
    private final UUID ownerId = UUID.randomUUID();
    private final UUID objectId = UUID.randomUUID();
    private final StoredObjectReference reference = new StoredObjectReference(objectId, "catalog", "SKU", ownerId);

    @Test
    void readyObjectWinsAfterExpiryCheckEvenForAnOldCatalogStage() {
        var staged = attachment(Instant.now().minus(25, ChronoUnit.HOURS));
        when(transactions.due()).thenReturn(List.of(staged));
        when(storage.expirePending(reference)).thenReturn(false);
        when(storage.find(reference)).thenReturn(Optional.of(snapshot(StorageObjectStatus.READY)));

        reconciler.reconcile();

        var order = inOrder(transactions, storage);
        order.verify(transactions).due();
        order.verify(storage).expirePending(reference);
        order.verify(storage).find(reference);
        order.verify(transactions).publish(staged.getId());
        verifyNoMoreInteractions(transactions, storage);
    }

    @Test
    void skipsStorageDeletionWhenStageWasPublishedBeforeRetirement() {
        var staged = attachment(Instant.now());
        var imageId = UUID.randomUUID();
        when(transactions.due()).thenReturn(List.of(staged));
        when(storage.find(reference)).thenReturn(Optional.empty());
        when(transactions.retireStaged(staged.getId())).thenAnswer(invocation -> {
            staged.publish(imageId);
            return false;
        });

        reconciler.reconcile();

        assertThat(staged.getState()).isEqualTo(MediaAttachmentState.PUBLISHED);
        var order = inOrder(transactions, storage);
        order.verify(transactions).due();
        order.verify(storage).expirePending(reference);
        order.verify(storage).find(reference);
        order.verify(transactions).retireStaged(staged.getId());
        verifyNoMoreInteractions(transactions, storage);
    }

    @Test
    void schedulesAnotherCheckWhenStorageStillReportsPendingRegardlessOfCatalogStageAge() {
        var staged = attachment(Instant.now().minus(25, ChronoUnit.HOURS));
        when(transactions.due()).thenReturn(List.of(staged));
        when(storage.find(reference)).thenReturn(Optional.of(snapshot(StorageObjectStatus.PENDING)));

        reconciler.reconcile();

        var order = inOrder(transactions, storage);
        order.verify(transactions).due();
        order.verify(storage).expirePending(reference);
        order.verify(storage).find(reference);
        order.verify(transactions).reschedule(eq(staged.getId()), any(Instant.class), eq(false));
        verifyNoMoreInteractions(transactions, storage);
    }

    @Test
    void missingObjectIsTreatedAsDeletedOnlyAfterAttachmentIsRetired() {
        var staged = attachment(Instant.now());
        when(transactions.due()).thenReturn(List.of(staged));
        when(storage.find(reference)).thenReturn(Optional.empty());
        when(transactions.retireStaged(staged.getId())).thenReturn(true);

        reconciler.reconcile();

        var order = inOrder(transactions, storage);
        order.verify(transactions).due();
        order.verify(storage).expirePending(reference);
        order.verify(storage).find(reference);
        order.verify(transactions).retireStaged(staged.getId());
        order.verify(storage).find(reference);
        order.verify(transactions).reschedule(eq(staged.getId()), any(Instant.class), eq(true));
        verifyNoMoreInteractions(transactions, storage);
    }

    @Test
    void storageExpiryCanRetireEvenARecentCatalogStageBeforeRequestingDeletion() {
        var staged = attachment(Instant.now());
        when(transactions.due()).thenReturn(List.of(staged));
        when(storage.expirePending(reference)).thenReturn(true);
        when(storage.find(reference)).thenReturn(Optional.of(snapshot(StorageObjectStatus.DELETE_PENDING)));
        when(transactions.retireStaged(staged.getId())).thenReturn(true);
        when(storage.requestDelete(reference)).thenReturn(true);

        reconciler.reconcile();

        var order = inOrder(transactions, storage);
        order.verify(transactions).due();
        order.verify(storage).expirePending(reference);
        order.verify(storage).find(reference);
        order.verify(transactions).retireStaged(staged.getId());
        order.verify(storage).find(reference);
        order.verify(storage).requestDelete(reference);
        order.verify(transactions).reschedule(eq(staged.getId()), any(Instant.class), eq(true));
        verifyNoMoreInteractions(transactions, storage);
    }

    @Test
    void retriesUnsuccessfulDeletionAndOnlyMarksDeletedAfterStorageConfirms() {
        var retired = attachment(Instant.now());
        retired.retire(Instant.now());
        when(transactions.due()).thenReturn(List.of(retired));
        when(storage.find(reference)).thenReturn(Optional.of(snapshot(StorageObjectStatus.DELETE_PENDING)));
        when(storage.requestDelete(reference)).thenReturn(false, true);
        var before = Instant.now();

        reconciler.reconcile();
        reconciler.reconcile();

        var order = inOrder(transactions, storage);
        var retries = ArgumentCaptor.forClass(Instant.class);
        order.verify(transactions).due();
        order.verify(storage).find(reference);
        order.verify(storage).requestDelete(reference);
        order.verify(transactions).reschedule(eq(retired.getId()), retries.capture(), eq(false));
        order.verify(transactions).due();
        order.verify(storage).find(reference);
        order.verify(storage).requestDelete(reference);
        order.verify(transactions).reschedule(eq(retired.getId()), retries.capture(), eq(true));
        verifyNoMoreInteractions(transactions, storage);
        assertThat(retries.getAllValues()).allSatisfy(retry -> assertThat(retry).isAfter(before));
    }

    private MediaAttachment attachment(Instant createdAt) {
        return new MediaAttachment(MediaOwnerType.SKU, ownerId, objectId,
                "sku-front", SHA256, "Front", 2, true, createdAt);
    }

    private StoredObjectSnapshot snapshot(StorageObjectStatus status) {
        return new StoredObjectSnapshot(objectId, status, PNG,
                status == StorageObjectStatus.READY ? 3L : null, status == StorageObjectStatus.READY ? SHA256 : null);
    }
}
