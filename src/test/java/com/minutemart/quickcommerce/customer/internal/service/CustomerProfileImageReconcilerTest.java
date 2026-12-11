package com.minutemart.quickcommerce.customer.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import com.minutemart.quickcommerce.customer.internal.entity.ProfileImageAttachment;
import com.minutemart.quickcommerce.customer.internal.enums.CustomerStatus;
import com.minutemart.quickcommerce.customer.internal.enums.ProfileImageState;
import com.minutemart.quickcommerce.customer.internal.repository.CustomerRepository;
import com.minutemart.quickcommerce.customer.internal.repository.ProfileImageAttachmentRepository;
import com.minutemart.quickcommerce.storage.api.StorageApi;
import com.minutemart.quickcommerce.storage.api.StorageObjectStatus;
import com.minutemart.quickcommerce.storage.api.StoredObjectReference;
import com.minutemart.quickcommerce.storage.api.StoredObjectSnapshot;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class CustomerProfileImageReconcilerTest {

    private static final String FINGERPRINT = "a".repeat(64);

    private final UUID accountId = UUID.randomUUID();
    private final UUID storageId = UUID.randomUUID();
    private final Customer customer =
            new Customer(accountId, "Aarav", null, LocalDate.of(1998, 5, 14), Instant.now());
    private final StoredObjectReference reference = new StoredObjectReference(
            storageId, "customer", "PROFILE_IMAGE", accountId);
    private final CustomerRepository customers = mock(CustomerRepository.class);
    private final ProfileImageAttachmentRepository attachments = mock(ProfileImageAttachmentRepository.class);
    private final StorageApi storage = mock(StorageApi.class);
    private CustomerProfileImageTransactions transactions;
    private CustomerProfileImageReconciler reconciler;

    @BeforeEach
    void setUp() {
        when(customers.findByAccountIdForUpdate(accountId)).thenReturn(Optional.of(customer));
        when(customers.findByAccountId(accountId)).thenReturn(Optional.of(customer));
        transactions = new CustomerProfileImageTransactions(
                customers, attachments, new CustomerProfileImageLifecycle(attachments), mock(EntityManager.class));
        reconciler = new CustomerProfileImageReconciler(transactions, storage);
    }

    @Test
    void recoversPublicationWhenObjectIsReadyButAttachmentIsStillStaged() {
        var staged = stageAt(Instant.now());
        storedAs(StorageObjectStatus.READY);

        reconciler.reconcile();

        assertThat(staged.getState()).isEqualTo(ProfileImageState.PUBLISHED);
        assertThat(customer.getProfileImageAttachmentId()).isEqualTo(staged.getId());
        assertThat(transactions.due()).isEmpty();
        verify(attachments).saveAndFlush(staged);
        var order = inOrder(storage);
        order.verify(storage).expirePending(reference);
        order.verify(storage).find(reference);
        verify(storage, never()).uploadReserved(any(), any());
        verify(storage, never()).requestDelete(reference);
    }

    @Test
    void cancelsReadyStageForInactiveProfileInsteadOfPublishing() {
        var staged = stageAt(Instant.now());
        ReflectionTestUtils.setField(customer, "status", CustomerStatus.INACTIVE);
        storedAs(StorageObjectStatus.READY);
        when(storage.requestDelete(reference)).thenReturn(true);

        reconciler.reconcile();

        assertThat(staged.getState()).isEqualTo(ProfileImageState.DELETED);
        assertThat(customer.getProfileImageAttachmentId()).isNull();
        verify(storage, never()).expirePending(reference);
        verify(storage).requestDelete(reference);
        verify(attachments, never()).saveAndFlush(staged);
    }

    @Test
    void leavesEvenAnOldStagePendingWhenStorageDoesNotExpireTheReservation() {
        var staged = stageAt(Instant.now().minus(25, ChronoUnit.HOURS));
        storedAs(StorageObjectStatus.PENDING);

        reconciler.reconcile();

        assertThat(staged.getState()).isEqualTo(ProfileImageState.STAGED);
        assertThat(staged.getRetryAt()).isAfter(Instant.now());
        assertThat(customer.getProfileImageAttachmentId()).isNull();
        verify(storage).expirePending(reference);
        verify(storage, never()).requestDelete(reference);
    }

    @Test
    void retiresStageAfterStorageAtomicallyExpiresItAndBeforeRequestingDeletion() {
        var staged = stageAt(Instant.now());
        when(storage.expirePending(reference)).thenReturn(true);
        storedAs(StorageObjectStatus.DELETE_PENDING);
        when(storage.requestDelete(reference)).thenAnswer(call -> {
            assertThat(staged.getState()).isEqualTo(ProfileImageState.DELETE_PENDING);
            return true;
        });

        reconciler.reconcile();

        assertThat(staged.getState()).isEqualTo(ProfileImageState.DELETED);
        assertThat(customer.getProfileImageAttachmentId()).isNull();
        verify(storage).requestDelete(reference);
    }

    @Test
    void requestDeleteFailuresKeepRetryScheduledUntilStorageConfirmsDeletion() {
        var image = stageAt(Instant.now());
        image.publish();
        customer.attachProfileImage(image.getId(), Instant.now());
        transactions.clear(accountId);
        storedAs(StorageObjectStatus.READY);
        when(storage.requestDelete(reference)).thenReturn(false)
                .thenThrow(new IllegalStateException("Storage unavailable")).thenReturn(true);

        reconciler.reconcile();
        assertPendingRetry(image);
        reconciler.reconcile();
        verify(storage).requestDelete(reference);

        image.retryLater(Instant.now().minusSeconds(1));
        reconciler.reconcile();
        assertPendingRetry(image);

        image.retryLater(Instant.now().minusSeconds(1));
        reconciler.reconcile();

        assertThat(image.getState()).isEqualTo(ProfileImageState.DELETED);
        assertThat(transactions.due()).isEmpty();
        assertThat(customer.getProfileImageAttachmentId()).isNull();
        verify(storage, times(3)).requestDelete(reference);
    }

    private ProfileImageAttachment stageAt(Instant createdAt) {
        var image = new ProfileImageAttachment(accountId, storageId, "profile-upload", FINGERPRINT, createdAt);
        when(attachments.findById(image.getId())).thenReturn(Optional.of(image));
        when(attachments.saveAndFlush(image)).thenReturn(image);
        when(attachments.findByStateInAndRetryAtLessThanEqualOrderByRetryAtAsc(any(), any(), any()))
                .thenAnswer(call -> {
                    List<ProfileImageState> states = call.getArgument(0);
                    Instant now = call.getArgument(1);
                    return states.contains(image.getState()) && !image.getRetryAt().isAfter(now)
                            ? List.of(image)
                            : List.of();
                });
        return image;
    }

    private void storedAs(StorageObjectStatus status) {
        boolean ready = status == StorageObjectStatus.READY;
        when(storage.find(reference)).thenReturn(Optional.of(new StoredObjectSnapshot(
                storageId, status, "image/png", ready ? 24L : null, ready ? FINGERPRINT : null)));
    }

    private static void assertPendingRetry(ProfileImageAttachment image) {
        assertThat(image.getState()).isEqualTo(ProfileImageState.DELETE_PENDING);
        assertThat(image.getRetryAt()).isAfter(Instant.now());
    }
}
