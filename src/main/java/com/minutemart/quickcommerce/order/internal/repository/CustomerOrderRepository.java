package com.minutemart.quickcommerce.order.internal.repository;

import com.minutemart.quickcommerce.order.internal.entity.CustomerOrder;
import com.minutemart.quickcommerce.order.internal.enums.OrderStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, UUID> {
    Optional<CustomerOrder> findByCustomerIdAndCheckoutKey(UUID customerId, String checkoutKey);
    Optional<CustomerOrder> findByIdAndCustomerId(UUID id, UUID customerId);
    boolean existsByCustomerIdAndCartIdAndCartRevision(UUID customerId, UUID cartId, long cartRevision);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o where o.id = :id")
    CustomerOrder lockById(@Param("id") UUID id);

    List<CustomerOrder> findTop50ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAt(
            OrderStatus status, Instant now);

    List<CustomerOrder> findTop100ByStatusOrderByIdAsc(OrderStatus status);
    List<CustomerOrder> findTop100ByStatusAndIdGreaterThanOrderByIdAsc(OrderStatus status, UUID cursor);

    List<CustomerOrder> findTop50ByReconcileAtLessThanEqualOrderByReconcileAt(Instant now);
}
