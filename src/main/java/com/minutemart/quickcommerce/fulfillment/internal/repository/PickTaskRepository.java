package com.minutemart.quickcommerce.fulfillment.internal.repository;

import com.minutemart.quickcommerce.fulfillment.internal.entity.PickTask;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PickTaskRepository extends JpaRepository<PickTask, UUID> {
    boolean existsByOrderId(UUID orderId);

    @Query("select t.orderId from PickTask t where t.orderId in :orders")
    Set<UUID> knownOrders(@Param("orders") List<UUID> orders);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from PickTask t where t.id = :id")
    Optional<PickTask> lockById(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PickTask> findByIdAndStoreId(UUID id, UUID storeId);

    List<PickTask> findByStoreIdOrderByDeadlineDescIdAsc(UUID storeId, Pageable page);

    List<PickTask> findTop50ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAt(
            PickStatus status, Instant now);

    List<PickTask> findTop100ByStatusInAndDeadlineLessThanEqualOrderByDeadline(
            Set<PickStatus> statuses, Instant now);
}
