package com.minutemart.quickcommerce.customer.internal.repository;

import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    Optional<Customer> findByAccountId(UUID accountId);
}
