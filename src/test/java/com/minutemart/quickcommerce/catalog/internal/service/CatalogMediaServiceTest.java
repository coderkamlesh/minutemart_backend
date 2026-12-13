package com.minutemart.quickcommerce.catalog.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.catalog.internal.dto.UploadSkuImageRequest;
import com.minutemart.quickcommerce.catalog.internal.entity.MediaAttachment;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaAttachmentState;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaOwnerType;
import com.minutemart.quickcommerce.shared.media.MediaException;
import com.minutemart.quickcommerce.storage.api.StorageApi;
import com.minutemart.quickcommerce.storage.api.StorageObjectStatus;
import com.minutemart.quickcommerce.storage.api.StoreObjectCommand;
import com.minutemart.quickcommerce.storage.api.StoredObjectContent;
import com.minutemart.quickcommerce.storage.api.StoredObjectReference;
import com.minutemart.quickcommerce.storage.api.StoredObjectSnapshot;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

class CatalogMediaServiceTest {

    private static final String KEY = "sku-front";
    private static final String PNG = "image/png";
    private static final String SHA256 = "a".repeat(64);
    private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00Z");

    private final CatalogMediaTransactions transactions = mock(CatalogMediaTransactions.class);
    private final StorageApi storage = mock(StorageApi.class);
    private final CatalogMediaService service = new CatalogMediaService(transactions, storage);

    private final UUID ownerId = UUID.randomUUID();
    private final UUID objectId = UUID.randomUUID();
    private final UUID imageId = UUID.randomUUID();
    private final StoredObjectReference reference = new StoredObjectReference(objectId, "catalog", "SKU", ownerId);

    @Test
    void reservesBeforeStagingAndUploadsBeforePublishing() throws IOException {
        var staged = attachment(CREATED_AT);
        when(transactions.stage(eq(MediaOwnerType.SKU), eq(ownerId), eq(objectId), eq(KEY), any(),
                eq("Front"), eq(2), eq(true))).thenReturn(staged);
        when(storage.store(any(), any(), any())).thenAnswer(invocation -> {
            Function<StoredObjectSnapshot, MediaAttachment> stage = invocation.getArgument(2);
            assertThat(stage.apply(snapshot(StorageObjectStatus.PENDING))).isSameAs(staged);
            assertThat(staged.getState()).isEqualTo(MediaAttachmentState.STAGED);
            InputStream uploaded = invocation.getArgument(1);
            var decoded = ImageIO.read(uploaded);
            assertThat(decoded).isNotNull();
            assertThat(decoded.getRGB(0, 0)).isEqualTo(0xff154a70);
            return staged;
        });
        when(transactions.publish(staged.getId())).thenAnswer(invocation -> {
            staged.publish(imageId);
            return staged;
        });

        var result = service.upload(MediaOwnerType.SKU, ownerId, " " + KEY + " ", png(),
                new UploadSkuImageRequest(KEY, " Front ", 2, true));

        assertThat(result.getImageId()).isEqualTo(imageId);
        assertThat(result.getState()).isEqualTo(MediaAttachmentState.PUBLISHED);
        var order = inOrder(transactions, storage);
        var reservation = ArgumentCaptor.forClass(StoreObjectCommand.class);
        order.verify(transactions).authorize(MediaOwnerType.SKU, ownerId);
        order.verify(storage).store(reservation.capture(), any(), any());
        StoreObjectCommand command = reservation.getValue();
        assertThat(command.ownerModule()).isEqualTo("catalog");
        assertThat(command.ownerType()).isEqualTo("SKU");
        assertThat(command.ownerId()).isEqualTo(ownerId);
        assertThat(command.contentType()).isEqualTo(PNG);
        assertThat(command.idempotencyKey()).isEqualTo(KEY);
        assertThat(command.requestFingerprint()).matches("[0-9a-f]{64}");
        order.verify(transactions).stage(MediaOwnerType.SKU, ownerId, objectId, KEY,
                command.requestFingerprint(), "Front", 2, true);
        order.verify(transactions).publish(staged.getId());
        verifyNoMoreInteractions(transactions, storage);
    }

    @Test
    void publishedReplayUsesSameIdentityForEquivalentMetadataWithoutWritingAgain() throws IOException {
        var published = attachment(CREATED_AT);
        published.publish(imageId);
        when(storage.store(any(), any(), any())).thenAnswer(stageWith(StorageObjectStatus.READY));
        when(transactions.stage(eq(MediaOwnerType.SKU), eq(ownerId), eq(objectId), eq(KEY), any(),
                eq("Front"), eq(2), eq(true))).thenReturn(published);

        var first = service.upload(MediaOwnerType.SKU, ownerId, KEY, png(),
                new UploadSkuImageRequest(KEY, "Front", 2, true));
        var replay = service.upload(MediaOwnerType.SKU, ownerId, " " + KEY + " ", png(),
                new UploadSkuImageRequest(KEY, " Front ", 2, true));

        assertThat(first).isSameAs(published);
        assertThat(replay).isSameAs(first);
        var order = inOrder(transactions, storage);
        var reservations = ArgumentCaptor.forClass(StoreObjectCommand.class);
        order.verify(transactions).authorize(MediaOwnerType.SKU, ownerId);
        order.verify(storage).store(reservations.capture(), any(), any());
        StoreObjectCommand command = reservations.getValue();
        order.verify(transactions).stage(MediaOwnerType.SKU, ownerId, objectId, KEY,
                command.requestFingerprint(), "Front", 2, true);
        order.verify(transactions).authorize(MediaOwnerType.SKU, ownerId);
        order.verify(storage).store(eq(command), any(), any());
        order.verify(transactions).stage(MediaOwnerType.SKU, ownerId, objectId, KEY,
                command.requestFingerprint(), "Front", 2, true);
        verifyNoMoreInteractions(transactions, storage);
    }

    @Test
    void changedMetadataUnderSameKeyConflictsBeforeAnotherStageOrUpload() throws IOException {
        var published = attachment(CREATED_AT);
        published.publish(imageId);
        when(storage.store(any(), any(), any()))
                .thenAnswer(stageWith(StorageObjectStatus.READY))
                .thenThrow(MediaException.conflict());
        when(transactions.stage(eq(MediaOwnerType.SKU), eq(ownerId), eq(objectId), eq(KEY), any(),
                eq("Front"), eq(2), eq(true))).thenReturn(published);
        service.upload(MediaOwnerType.SKU, ownerId, KEY, png(), new UploadSkuImageRequest(KEY, "Front", 2, true));

        assertThatThrownBy(() -> service.upload(MediaOwnerType.SKU, ownerId, KEY, png(),
                new UploadSkuImageRequest(KEY, "Back", 2, true)))
                .isInstanceOfSatisfying(MediaException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT));

        var order = inOrder(transactions, storage);
        var commands = ArgumentCaptor.forClass(StoreObjectCommand.class);
        order.verify(transactions).authorize(MediaOwnerType.SKU, ownerId);
        order.verify(storage).store(commands.capture(), any(), any());
        order.verify(transactions).stage(eq(MediaOwnerType.SKU), eq(ownerId), eq(objectId), eq(KEY), any(),
                eq("Front"), eq(2), eq(true));
        order.verify(transactions).authorize(MediaOwnerType.SKU, ownerId);
        order.verify(storage).store(commands.capture(), any(), any());
        verifyNoMoreInteractions(transactions, storage);
        var observed = commands.getAllValues();
        assertThat(observed.get(1).idempotencyKey()).isEqualTo(observed.getFirst().idempotencyKey());
        assertThat(observed.get(1).requestFingerprint()).isNotEqualTo(observed.getFirst().requestFingerprint());
    }

    @Test
    void invalidImageNeverReservesStorage() {
        assertThatThrownBy(() -> service.upload(MediaOwnerType.SKU, ownerId, KEY,
                new ByteArrayInputStream(new byte[]{1, 2, 3}), null))
                .isInstanceOfSatisfying(MediaException.class,
                        ex -> assertThat(ex.getCode().name()).isEqualTo("INVALID_IMAGE"));

        verify(transactions).authorize(MediaOwnerType.SKU, ownerId);
        verifyNoMoreInteractions(transactions);
        verifyNoInteractions(storage);
    }

    @Test
    void reservationsBeingDeletedOrAlreadyDeletedConflictBeforeStaging() throws IOException {
        when(storage.store(any(), any(), any())).thenAnswer(stageWith(StorageObjectStatus.DELETE_PENDING))
                .thenAnswer(stageWith(StorageObjectStatus.DELETED));
        var metadata = new UploadSkuImageRequest(KEY, "Front", 2, true);

        for (int attempt = 0; attempt < 2; attempt++) {
            assertThatThrownBy(() -> service.upload(MediaOwnerType.SKU, ownerId, KEY, png(), metadata))
                    .isInstanceOfSatisfying(MediaException.class,
                            ex -> assertThat(ex.getCode().name()).isEqualTo("MEDIA_CONFLICT"));
        }

        var order = inOrder(transactions, storage);
        order.verify(transactions).authorize(MediaOwnerType.SKU, ownerId);
        order.verify(storage).store(any(StoreObjectCommand.class), any(), any());
        order.verify(transactions).authorize(MediaOwnerType.SKU, ownerId);
        order.verify(storage).store(any(StoreObjectCommand.class), any(), any());
        verifyNoMoreInteractions(transactions, storage);
    }

    @Test
    void failedUploadDoesNotPublishOrRetireTheStagedAttachment() throws IOException {
        var staged = attachment(CREATED_AT);
        when(transactions.stage(eq(MediaOwnerType.SKU), eq(ownerId), eq(objectId), eq(KEY), any(),
                eq("Front"), eq(2), eq(true))).thenReturn(staged);
        var unavailable = new IllegalStateException("Storage unavailable");
        when(storage.store(any(), any(), any())).thenAnswer(call -> {
            Function<StoredObjectSnapshot, MediaAttachment> stage = call.getArgument(2);
            assertThat(stage.apply(snapshot(StorageObjectStatus.PENDING))).isSameAs(staged);
            throw unavailable;
        });

        assertThatThrownBy(() -> service.upload(MediaOwnerType.SKU, ownerId, KEY, png(),
                new UploadSkuImageRequest(KEY, "Front", 2, true))).isSameAs(unavailable);

        assertThat(staged.getState()).isEqualTo(MediaAttachmentState.STAGED);
        var order = inOrder(transactions, storage);
        order.verify(transactions).authorize(MediaOwnerType.SKU, ownerId);
        order.verify(storage).store(any(StoreObjectCommand.class), any(), any());
        order.verify(transactions).stage(eq(MediaOwnerType.SKU), eq(ownerId), eq(objectId), eq(KEY), any(),
                eq("Front"), eq(2), eq(true));
        verifyNoMoreInteractions(transactions, storage);
    }

    @Test
    void downloadChecksVisibilityAgainBeforeLazilyOpeningReadyStorage() throws IOException {
        byte[] bytes = {1, 2, 3};
        when(transactions.visible(MediaOwnerType.SKU, ownerId, imageId)).thenReturn(reference);
        when(storage.find(reference)).thenReturn(Optional.of(new StoredObjectSnapshot(
                objectId, StorageObjectStatus.READY, PNG, (long) bytes.length, SHA256)));
        when(storage.open(reference)).thenReturn(Optional.of(new StoredObjectContent(
                new ByteArrayInputStream(bytes), PNG, bytes.length, SHA256)));

        var download = service.download(MediaOwnerType.SKU, ownerId, imageId);

        assertThat(download.contentType()).isEqualTo(PNG);
        assertThat(download.sizeBytes()).isEqualTo(bytes.length);
        assertThat(download.sha256()).isEqualTo(SHA256);
        var order = inOrder(transactions, storage);
        order.verify(transactions).visible(MediaOwnerType.SKU, ownerId, imageId);
        order.verify(storage).find(reference);
        verifyNoMoreInteractions(transactions, storage);

        try (var stream = download.source().getInputStream()) {
            assertThat(stream.readAllBytes()).containsExactly(bytes);
        }
        order.verify(transactions).visible(MediaOwnerType.SKU, ownerId, imageId);
        order.verify(storage).open(reference);
        verifyNoMoreInteractions(transactions, storage);
    }

    @Test
    void downloadDoesNotOpenStorageIfAttachmentStopsBeingVisible() {
        when(transactions.visible(MediaOwnerType.SKU, ownerId, imageId)).thenReturn(reference)
                .thenThrow(MediaException.notFound());
        when(storage.find(reference)).thenReturn(Optional.of(snapshot(StorageObjectStatus.READY)));

        var download = service.download(MediaOwnerType.SKU, ownerId, imageId);

        assertThatThrownBy(() -> download.source().getInputStream()).isInstanceOfSatisfying(
                MediaException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        var order = inOrder(transactions, storage);
        order.verify(transactions).visible(MediaOwnerType.SKU, ownerId, imageId);
        order.verify(storage).find(reference);
        order.verify(transactions).visible(MediaOwnerType.SKU, ownerId, imageId);
        verifyNoMoreInteractions(transactions, storage);
    }

    @Test
    void pendingObjectIsNotDownloadable() {
        when(transactions.visible(MediaOwnerType.SKU, ownerId, imageId)).thenReturn(reference);
        when(storage.find(reference)).thenReturn(Optional.of(snapshot(StorageObjectStatus.PENDING)));

        assertThatThrownBy(() -> service.download(MediaOwnerType.SKU, ownerId, imageId))
                .isInstanceOfSatisfying(MediaException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));

        verify(storage).find(reference);
        verifyNoMoreInteractions(storage);
    }

    private MediaAttachment attachment(Instant createdAt) {
        return new MediaAttachment(MediaOwnerType.SKU, ownerId, objectId, KEY, SHA256, "Front", 2, true, createdAt);
    }

    private org.mockito.stubbing.Answer<MediaAttachment> stageWith(StorageObjectStatus status) {
        return call -> {
            Function<StoredObjectSnapshot, MediaAttachment> stage = call.getArgument(2);
            return stage.apply(snapshot(status));
        };
    }

    private StoredObjectSnapshot snapshot(StorageObjectStatus status) {
        return new StoredObjectSnapshot(objectId, status, PNG,
                status == StorageObjectStatus.READY ? 3L : null, status == StorageObjectStatus.READY ? SHA256 : null);
    }

    private static InputStream png() throws IOException {
        var image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, 0xff154a70);
        var bytes = new ByteArrayOutputStream();
        assertThat(ImageIO.write(image, "png", bytes)).isTrue();
        return new ByteArrayInputStream(bytes.toByteArray());
    }
}
