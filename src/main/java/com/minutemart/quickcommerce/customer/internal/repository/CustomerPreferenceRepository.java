package com.minutemart.quickcommerce.customer.internal.repository;

import com.minutemart.quickcommerce.customer.internal.entity.CustomerPreference;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerPreferenceRepository extends JpaRepository<CustomerPreference, UUID> {

    Optional<CustomerPreference> findByCustomerId(UUID customerId);
}
