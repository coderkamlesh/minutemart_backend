package com.minutemart.quickcommerce.payment.internal.repository;

import com.minutemart.quickcommerce.payment.internal.entity.PaymentAttempt;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentAttemptRepository extends JpaRepository<PaymentAttempt, UUID> {
    Optional<PaymentAttempt> findByPaymentIdAndId(UUID paymentId, UUID id);
    List<PaymentAttempt> findAllByPaymentIdOrderByCreatedAtAsc(UUID paymentId);
}
