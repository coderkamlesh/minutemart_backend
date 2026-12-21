package com.minutemart.quickcommerce.payment.internal.repository;

import com.minutemart.quickcommerce.payment.internal.entity.Refund;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefundRepository extends JpaRepository<Refund, UUID> {
    Optional<Refund> findByCaptureId(UUID captureId);
    List<Refund> findAllByPaymentIdOrderByCreatedAtAsc(UUID paymentId);
}
