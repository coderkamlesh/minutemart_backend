package com.minutemart.quickcommerce.customer.internal.repository;

import com.minutemart.quickcommerce.customer.internal.entity.CustomerAddress;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerAddressRepository extends JpaRepository<CustomerAddress, UUID> {

    List<CustomerAddress> findAllByCustomerIdOrderByDefaultAddressDescUpdatedAtDesc(UUID customerId);

    Optional<CustomerAddress> findByIdAndCustomerId(UUID id, UUID customerId);

    Optional<CustomerAddress> findByCustomerIdAndDefaultAddressTrue(UUID customerId);

    Optional<CustomerAddress> findFirstByCustomerIdAndIdNotOrderByUpdatedAtDesc(UUID customerId, UUID excludedId);

    long countByCustomerId(UUID customerId);
}
