package com.minutemart.quickcommerce.store.internal.repository;

import com.minutemart.quickcommerce.store.internal.entity.ReplenishmentRequest;
import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentStatus;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReplenishmentRequestRepository extends JpaRepository<ReplenishmentRequest, UUID> {
    Optional<ReplenishmentRequest> findByStoreIdAndIdempotencyKey(UUID storeId, String idempotencyKey);

    Optional<ReplenishmentRequest> findByIdAndStoreId(UUID id, UUID storeId);

    @Query("""
            select r from ReplenishmentRequest r
            where r.storeId = :storeId and (:status is null or r.status = :status)
            order by r.requestedAt desc, r.id
            """)
    Page<ReplenishmentRequest> list(@Param("storeId") UUID storeId,
            @Param("status") ReplenishmentStatus status, Pageable page);

    @Query("""
            select r from ReplenishmentRequest r
            where r.warehouseId = :warehouseId and r.status = :status
            order by case
                when r.priority = com.minutemart.quickcommerce.store.internal.enums.ReplenishmentPriority.URGENT then 0
                when r.priority = com.minutemart.quickcommerce.store.internal.enums.ReplenishmentPriority.HIGH then 1
                else 2 end,
                r.submittedAt, r.id
            """)
    Page<ReplenishmentRequest> queue(@Param("warehouseId") UUID warehouseId,
            @Param("status") ReplenishmentStatus status, Pageable page);

    @Query("""
            select r.storeId from ReplenishmentRequest r
            where r.id = :id and r.warehouseId = :warehouseId and r.submittedAt is not null
            """)
    Optional<UUID> submittedStoreId(@Param("warehouseId") UUID warehouseId, @Param("id") UUID id);

    @Query("""
            select r from ReplenishmentRequest r
            where r.id = :id and r.warehouseId = :warehouseId and r.submittedAt is not null
            """)
    Optional<ReplenishmentRequest> findSubmitted(@Param("warehouseId") UUID warehouseId, @Param("id") UUID id);

    @Query("select r.id from ReplenishmentRequest r where r.status in :statuses order by r.id")
    List<UUID> firstApprovedIds(@Param("statuses") Set<ReplenishmentStatus> statuses, Pageable page);

    @Query("""
            select r.id from ReplenishmentRequest r
            where r.status in :statuses and r.id > :cursorId order by r.id
            """)
    List<UUID> approvedIdsAfter(@Param("statuses") Set<ReplenishmentStatus> statuses,
            @Param("cursorId") UUID cursorId, Pageable page);
}
