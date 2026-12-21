package com.minutemart.quickcommerce.customer.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import com.minutemart.quickcommerce.customer.internal.entity.ProfileImageAttachment;
import com.minutemart.quickcommerce.customer.internal.enums.CustomerErrorCode;
import com.minutemart.quickcommerce.customer.internal.enums.CustomerStatus;
import com.minutemart.quickcommerce.customer.internal.enums.ProfileImageState;
import com.minutemart.quickcommerce.customer.internal.exception.CustomerException;
import com.minutemart.quickcommerce.customer.internal.repository.CustomerRepository;
import com.minutemart.quickcommerce.customer.internal.repository.ProfileImageAttachmentRepository;
import com.minutemart.quickcommerce.shared.media.ImageSanitizer;
import com.minutemart.quickcommerce.shared.media.MediaException;
import com.minutemart.quickcommerce.storage.api.StorageApi;
import com.minutemart.quickcommerce.storage.api.StorageObjectStatus;
import com.minutemart.quickcommerce.storage.api.StoreObjectCommand;
import com.minutemart.quickcommerce.storage.api.StoredObjectReference;
import com.minutemart.quickcommerce.storage.api.StoredObjectSnapshot;
import jakarta.persistence.EntityManager;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import javax.imageio.ImageIO;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

class CustomerProfileImageServiceTest {

    private static final int PIXEL = 0xff795a3b;
    private static final String KEY = "profile-upload";
    private static final String PNG = "image/png";
    private static final String FINGERPRINT = "a".repeat(64);

    private final UUID accountId = UUID.randomUUID();
    private final UUID storageId = UUID.randomUUID();
    private final Customer customer =
            new Customer(accountId, "Aarav", "Sharma", LocalDate.of(1998, 5, 14), Instant.now());
    private final Map<UUID, ProfileImageAttachment> rows = new HashMap<>();
    private final CustomerRepository customers = mock(CustomerRepository.class);
    private final ProfileImageAttachmentRepository attachments = mock(ProfileImageAttachmentRepository.class);
    private final StorageApi storage = mock(StorageApi.class);
    private CustomerProfileImageTransactions transactions;
    private CustomerProfileImageService service;

    @BeforeEach
    void setUp() {
        when(customers.findByAccountIdForUpdate(accountId)).thenReturn(Optional.of(customer));
        when(customers.findStatusByAccountId(accountId)).thenAnswer(call -> Optional.of(customer.getStatus()));
        when(attachments.findById(any())).thenAnswer(call -> Optional.ofNullable(rows.get(call.getArgument(0))));
        when(attachments.findVisibleObject(eq(accountId), any(), eq(ProfileImageState.PUBLISHED),
                eq(CustomerStatus.ACTIVE))).thenAnswer(call ->
                Optional.ofNullable(rows.get(call.getArgument(1)))
                        .filter(image -> image.getId().equals(customer.getProfileImageAttachmentId()))
                        .filter(image -> image.getState() == ProfileImageState.PUBLISHED)
                        .map(ProfileImageAttachment::getStorageObjectId));
        when(attachments.findByAccountIdAndIdempotencyKey(eq(accountId), any())).thenAnswer(call ->
                rows.values().stream().filter(row -> row.getIdempotencyKey().equals(call.getArgument(1))).findFirst());
        when(attachments.findByAccountIdAndState(eq(accountId), any())).thenAnswer(call ->
                rows.values().stream().filter(row -> row.getState() == call.<ProfileImageState>getArgument(1)).toList());
        when(attachments.saveAndFlush(any(ProfileImageAttachment.class))).thenAnswer(call -> {
            ProfileImageAttachment row = call.getArgument(0);
            rows.put(row.getId(), row);
            return row;
        });
        when(attachments.findByStateInAndRetryAtLessThanEqualOrderByRetryAtAsc(any(), any(), any()))
                .thenAnswer(call -> {
                    List<ProfileImageState> states = call.getArgument(0);
                    Instant now = call.getArgument(1);
                    return rows.values().stream()
                            .filter(row -> states.contains(row.getState()) && !row.getRetryAt().isAfter(now))
                            .toList();
                });
        transactions = new CustomerProfileImageTransactions(
                customers, attachments, new CustomerProfileImageLifecycle(attachments), mock(EntityManager.class));
        service = new CustomerProfileImageService(transactions, storage);
    }

    @Test
    void persistsStageBeforeWritingSanitizedBytesAndPublishesAfterWriting() throws Exception {
        byte[] source = png();
        var reservation = command(source);
        var reference = new StoredObjectReference(storageId, "customer", "PROFILE_IMAGE", accountId);
        when(storage.store(eq(reservation), any(), any())).thenAnswer(call -> {
            Function<StoredObjectSnapshot, ProfileImageAttachment> stage = call.getArgument(2);
            var staged = stage.apply(pending());
            assertThat(staged).isSameAs(onlyAttachment());
            assertThat(staged.getState()).isEqualTo(ProfileImageState.STAGED);
            assertThat(staged.getStorageObjectId()).isEqualTo(storageId);
            assertThat(staged.getFingerprint()).isEqualTo(reservation.requestFingerprint());
            assertThat(customer.getProfileImageAttachmentId()).isNull();
            assertMediaStatus(() -> transactions.visible(accountId, staged.getId()), HttpStatus.NOT_FOUND);
            InputStream body = call.getArgument(1);
            var decoded = ImageIO.read(body);
            assertThat(decoded).isNotNull();
            assertThat(decoded.getRGB(0, 0)).isEqualTo(PIXEL);
            return staged;
        });

        service.upload(accountId, " " + KEY + " ", new ByteArrayInputStream(source));

        var image = onlyAttachment();
        assertThat(image.getState()).isEqualTo(ProfileImageState.PUBLISHED);
        assertThat(transactions.visible(accountId, image.getId())).isEqualTo(reference);
        var order = inOrder(storage, attachments);
        order.verify(storage).store(eq(reservation), any(), any());
        order.verify(attachments, times(2)).saveAndFlush(image);
    }

    @Test
    void sameKeyAndPayloadReplayKeepsPublicationWithoutReuploading() throws Exception {
        byte[] source = png();
        var reservation = command(source);
        when(storage.store(eq(reservation), any(), any())).thenAnswer(call -> {
            Function<StoredObjectSnapshot, ProfileImageAttachment> stage = call.getArgument(2);
            return stage.apply(rows.isEmpty() ? pending() : ready(onlyAttachment()));
        });

        service.upload(accountId, KEY, new ByteArrayInputStream(source));
        var published = onlyAttachment();
        Instant publicationTime = customer.getUpdatedAt();
        service.upload(accountId, KEY, new ByteArrayInputStream(source));

        assertThat(onlyAttachment()).isSameAs(published);
        assertThat(customer.getProfileImageAttachmentId()).isEqualTo(published.getId());
        assertThat(customer.getUpdatedAt()).isEqualTo(publicationTime);
        verify(storage, times(2)).store(eq(reservation), any(), any());
        verify(attachments, times(2)).saveAndFlush(published);
    }

    @Test
    void stagingRejectsADifferentFingerprintForTheSameKey() {
        var staged = transactions.stage(accountId, storageId, KEY, FINGERPRINT);

        assertMediaStatus(() -> transactions.stage(accountId, storageId, KEY, "b".repeat(64)), HttpStatus.CONFLICT);

        assertThat(onlyAttachment()).isSameAs(staged);
        assertThat(staged.getState()).isEqualTo(ProfileImageState.STAGED);
        assertThat(customer.getProfileImageAttachmentId()).isNull();
    }

    @Test
    void terminalStorageReservationsAreRejectedBeforeStaging() throws Exception {
        byte[] source = png();
        var reservation = command(source);

        for (var state : List.of(StorageObjectStatus.DELETE_PENDING, StorageObjectStatus.DELETED)) {
            when(storage.store(eq(reservation), any(), any())).thenAnswer(call -> {
                Function<StoredObjectSnapshot, ProfileImageAttachment> stage = call.getArgument(2);
                return stage.apply(new StoredObjectSnapshot(storageId, state, PNG, null, null));
            });

            assertMediaStatus(() -> service.upload(accountId, KEY, new ByteArrayInputStream(source)),
                    HttpStatus.CONFLICT);
        }

        assertThat(rows).isEmpty();
        assertThat(customer.getProfileImageAttachmentId()).isNull();
        verifyNoInteractions(attachments);
        verify(storage, times(2)).store(eq(reservation), any(), any());
    }

    @Test
    void storageFailureDoesNotPublishAndLeavesStageForRecovery() throws Exception {
        byte[] source = png();
        var reservation = command(source);
        var reference = new StoredObjectReference(storageId, "customer", "PROFILE_IMAGE", accountId);
        when(storage.store(eq(reservation), any(), any())).thenAnswer(call -> {
            Function<StoredObjectSnapshot, ProfileImageAttachment> stage = call.getArgument(2);
            stage.apply(pending());
            throw new IllegalStateException("Storage reply lost");
        });

        assertThatThrownBy(() -> service.upload(accountId, KEY, new ByteArrayInputStream(source)))
                .isInstanceOf(IllegalStateException.class).hasMessage("Storage reply lost");
        var staged = onlyAttachment();
        assertThat(staged.getState()).isEqualTo(ProfileImageState.STAGED);
        assertThat(customer.getProfileImageAttachmentId()).isNull();
        assertThat(transactions.due()).containsExactly(staged);
        verify(storage).store(eq(reservation), any(), any());
        verify(storage, never()).delete(reference);
    }

    @Test
    void inactiveProfileCannotUploadBeforeSanitizingOrReserving() {
        ReflectionTestUtils.setField(customer, "status", CustomerStatus.INACTIVE);

        assertThatThrownBy(() -> service.upload(accountId, KEY, InputStream.nullInputStream()))
                .isInstanceOfSatisfying(CustomerException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(ex.getCode()).isEqualTo(CustomerErrorCode.CUSTOMER_INACTIVE);
                });
        verifyNoInteractions(storage);
    }

    @Test
    void replacementRetiresOldImageAndClearCancelsInFlightUpload() {
        var original = publish(KEY);
        var replacement = publish("replace");
        var inFlight = transactions.stage(accountId, UUID.randomUUID(), "in-flight", FINGERPRINT);

        assertThat(customer.getProfileImageAttachmentId()).isEqualTo(replacement.getId());
        assertThat(original.getState()).isEqualTo(ProfileImageState.DELETE_PENDING);
        assertMediaStatus(() -> service.download(accountId, original.getId()), HttpStatus.NOT_FOUND);

        service.clear(accountId);

        assertThat(customer.getProfileImageUrl()).isNull();
        assertThat(replacement.getState()).isEqualTo(ProfileImageState.DELETE_PENDING);
        assertThat(inFlight.getState()).isEqualTo(ProfileImageState.DELETE_PENDING);
        assertThat(transactions.due()).containsExactlyInAnyOrder(original, replacement, inFlight);
        assertMediaStatus(() -> transactions.publish(inFlight.getId()), HttpStatus.CONFLICT);
        assertMediaStatus(
                () -> transactions.stage(accountId, inFlight.getStorageObjectId(), "in-flight", FINGERPRINT),
                HttpStatus.CONFLICT);
        assertThat(customer.getProfileImageAttachmentId()).isNull();
        verifyNoInteractions(storage);
    }

    @Test
    void downloadRechecksVisibilityBeforeOpeningStorageStream() {
        var published = publish(KEY);
        var reference = reference(published);
        when(storage.find(reference)).thenReturn(Optional.of(ready(published)));

        var download = service.download(accountId, published.getId());
        verify(storage, never()).open(reference);
        service.clear(accountId);

        assertMediaStatus(() -> download.source().getInputStream(), HttpStatus.NOT_FOUND);
        verify(storage, never()).open(reference);
    }

    private StoreObjectCommand command(byte[] source) {
        return new StoreObjectCommand(
                "customer", "PROFILE_IMAGE", accountId, PNG, KEY, ImageSanitizer.sha256(source));
    }

    private StoredObjectSnapshot pending() {
        return new StoredObjectSnapshot(storageId, StorageObjectStatus.PENDING, PNG, null, null);
    }

    private ProfileImageAttachment publish(String key) {
        var staged = transactions.stage(accountId, UUID.randomUUID(), key, FINGERPRINT);
        return transactions.publish(staged.getId());
    }

    private ProfileImageAttachment onlyAttachment() {
        assertThat(rows).hasSize(1);
        return rows.values().iterator().next();
    }

    private StoredObjectReference reference(ProfileImageAttachment image) {
        return new StoredObjectReference(image.getStorageObjectId(), "customer", "PROFILE_IMAGE", accountId);
    }

    private static StoredObjectSnapshot ready(ProfileImageAttachment image) {
        return new StoredObjectSnapshot(image.getStorageObjectId(), StorageObjectStatus.READY, PNG, 24L, FINGERPRINT);
    }

    private static byte[] png() throws IOException {
        var image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, PIXEL);
        var output = new ByteArrayOutputStream();
        assertThat(ImageIO.write(image, "png", output)).isTrue();
        return output.toByteArray();
    }

    private static void assertMediaStatus(ThrowingCallable call, HttpStatus status) {
        assertThatThrownBy(call).isInstanceOfSatisfying(MediaException.class,
                ex -> assertThat(ex.getStatus()).isEqualTo(status));
    }
}
