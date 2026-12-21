package com.minutemart.quickcommerce.fulfillment.internal.repository;

import com.minutemart.quickcommerce.fulfillment.internal.entity.PickScan;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PickScanRepository extends JpaRepository<PickScan, UUID> {
    Optional<PickScan> findByTaskIdAndOperationId(UUID taskId, UUID operationId);
}
