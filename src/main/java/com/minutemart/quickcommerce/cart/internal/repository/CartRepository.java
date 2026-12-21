package com.minutemart.quickcommerce.cart.internal.repository;

import com.minutemart.quickcommerce.cart.internal.entity.Cart;
import com.minutemart.quickcommerce.cart.internal.enums.CartStatus;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CartRepository extends JpaRepository<Cart, UUID> {

    Optional<Cart> findByCustomerIdAndStatus(UUID customerId, CartStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cart c where c.customerId = :customerId and c.status = :status")
    Optional<Cart> findByCustomerIdAndStatusForUpdate(@Param("customerId") UUID customerId,
            @Param("status") CartStatus status);
}
