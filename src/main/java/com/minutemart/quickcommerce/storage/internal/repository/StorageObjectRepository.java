package com.minutemart.quickcommerce.storage.internal.repository;

import com.minutemart.quickcommerce.storage.api.StorageObjectStatus;
import com.minutemart.quickcommerce.storage.internal.entity.StorageObject;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StorageObjectRepository extends JpaRepository<StorageObject, UUID> {

    Optional<StorageObject> findByOwnerModuleAndOwnerTypeAndOwnerIdAndIdempotencyKey(
            String ownerModule, String ownerType, UUID ownerId, String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from StorageObject o where o.id = :id")
    Optional<StorageObject> findByIdForUpdate(@Param("id") UUID id);

    List<StorageObject> findAllByStatusAndReservationExpiresAtBeforeOrderByReservationExpiresAtAsc(
            StorageObjectStatus status, Instant expiresAt, Pageable pageable);

    List<StorageObject> findAllByStatusOrderByUpdatedAtAsc(
            StorageObjectStatus status, Pageable pageable);
}
