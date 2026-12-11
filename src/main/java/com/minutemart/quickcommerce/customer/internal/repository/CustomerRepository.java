package com.minutemart.quickcommerce.customer.internal.repository;

import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import com.minutemart.quickcommerce.customer.internal.enums.CustomerStatus;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    Optional<Customer> findByAccountId(UUID accountId);

    @Query("select c.status from Customer c where c.accountId = :accountId")
    Optional<CustomerStatus> findStatusByAccountId(@Param("accountId") UUID accountId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Customer c where c.accountId = :accountId")
    Optional<Customer> findByAccountIdForUpdate(@Param("accountId") UUID accountId);
}
