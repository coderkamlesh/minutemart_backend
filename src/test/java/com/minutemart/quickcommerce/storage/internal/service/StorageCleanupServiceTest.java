package com.minutemart.quickcommerce.storage.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.storage.internal.adapter.FakeObjectStorageAdapter;
import com.minutemart.quickcommerce.storage.internal.config.StorageProperties;
import com.minutemart.quickcommerce.storage.internal.enums.StorageBackend;
import com.minutemart.quickcommerce.storage.internal.entity.RetiredObjectAttempt;
import com.minutemart.quickcommerce.storage.internal.repository.RetiredObjectAttemptRepository;
import com.minutemart.quickcommerce.storage.internal.repository.StorageObjectRepository;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class StorageCleanupServiceTest {

    @Test
    void retentionStartsAtFirstSuccessAndRequiresSuccessfulFinalDelete() {
        var retiredRepository = mock(RetiredObjectAttemptRepository.class);
        var transactions = new StorageObjectTransactionService(
                mock(StorageObjectRepository.class), retiredRepository, mock(EntityManager.class));
        UUID id = UUID.randomUUID();
        var retired = new RetiredObjectAttempt(UUID.randomUUID(), "fake", "objects/old", Instant.EPOCH);
        when(retiredRepository.findById(id)).thenReturn(Optional.of(retired));
        Duration delay = Duration.ofMinutes(5);
        Duration retention = Duration.ofHours(1);
        Instant first = Instant.EPOCH.plus(Duration.ofDays(2));
        Instant deadline = first.plus(retention);

        transactions.recordRetiredDelete(id, first, delay, retention, true);
        transactions.recordRetiredDelete(id, deadline.minusSeconds(1), delay, retention, true);
        transactions.recordRetiredDelete(id, deadline, delay, retention, false);
        verify(retiredRepository, never()).delete(retired);
        assertThat(retired.getNextCheckAt()).isEqualTo(deadline.plus(delay));

        transactions.recordRetiredDelete(id, deadline.plus(delay), delay, retention, true);
        verify(retiredRepository).delete(retired);
    }

    @Test
    void rechecksMissingRetiredKeyAndDeletesALateWriteWithoutTouchingTheWinningKey() {
        var storageRepository = mock(StorageObjectRepository.class);
        var retiredRepository = mock(RetiredObjectAttemptRepository.class);
        var transactions = new StorageObjectTransactionService(
                storageRepository, retiredRepository, mock(EntityManager.class));
        var adapter = new FakeObjectStorageAdapter();
        Duration cleanupDelay = Duration.ofMinutes(5);
        var cleanup = new StorageCleanupService(transactions, adapter, new StorageProperties(
                StorageBackend.LOCAL, 100, Duration.ofHours(1), Duration.ofMinutes(10), cleanupDelay, Duration.ofHours(1), java.nio.file.Path.of("."), null));
        UUID attemptId = UUID.randomUUID();
        String bucket = "fake";
        String retiredKey = "objects/retired";
        String winningKey = "objects/winner";
        String contentType = "image/png";
        var retired = new RetiredObjectAttempt(UUID.randomUUID(), bucket, retiredKey, Instant.EPOCH);
        ReflectionTestUtils.setField(retired, "id", attemptId);
        when(retiredRepository.findById(attemptId)).thenReturn(Optional.of(retired));
        when(retiredRepository.findByNextCheckAtLessThanEqualOrderByNextCheckAtAsc(any(), any()))
                .thenAnswer(invocation -> {
                    Instant cutoff = invocation.getArgument(0);
                    return retired.getNextCheckAt().isAfter(cutoff) ? List.of() : List.of(retired);
                });
        when(storageRepository.findAllByStatusAndReservationExpiresAtBeforeOrderByReservationExpiresAtAsc(any(), any(), any()))
                .thenReturn(List.of());
        when(storageRepository.findAllByStatusOrderByUpdatedAtAsc(any(), any())).thenReturn(List.of());
        adapter.put(bucket, winningKey, new byte[] {1}, contentType);

        assertThat(adapter.head(bucket, retiredKey)).isEmpty();
        cleanup.cleanupOnce();

        verify(retiredRepository).saveAndFlush(retired);
        Instant firstDeletion = retired.getDeletedAt();
        assertThat(firstDeletion).isNotNull();
        assertThat(retired.getNextCheckAt()).isEqualTo(firstDeletion.plus(cleanupDelay));

        adapter.put(bucket, retiredKey, new byte[] {2}, contentType);
        // Make the persisted tombstone due again without sleeping or altering its first-deleted marker.
        ReflectionTestUtils.setField(retired, "nextCheckAt", Instant.EPOCH);
        cleanup.cleanupOnce();

        assertThat(adapter.head(bucket, retiredKey)).isEmpty();
        assertThat(adapter.head(bucket, winningKey)).isPresent();
        assertThat(retired.getDeletedAt()).isEqualTo(firstDeletion);
        assertThat(retired.getNextCheckAt().isAfter(Instant.EPOCH)).isTrue();
    }
}
