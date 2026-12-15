package com.minutemart.quickcommerce.customer.internal.service;

import com.minutemart.quickcommerce.customer.api.CustomerIdentityApi;
import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import com.minutemart.quickcommerce.customer.internal.enums.CustomerStatus;
import com.minutemart.quickcommerce.customer.internal.repository.CustomerRepository;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CustomerIdentityQueryService implements CustomerIdentityApi {

    private final CustomerRepository customerRepository;

    @Override
    public Optional<UUID> findActiveCustomerIdByAccountId(UUID accountId) {
        if (accountId == null) {
            return Optional.empty();
        }
        return customerRepository.findByAccountId(accountId)
                .filter(customer -> customer.getStatus() == CustomerStatus.ACTIVE)
                .map(Customer::getId);
    }
}
