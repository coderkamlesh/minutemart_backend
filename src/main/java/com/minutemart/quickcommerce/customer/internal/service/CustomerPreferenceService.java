package com.minutemart.quickcommerce.customer.internal.service;

import com.minutemart.quickcommerce.customer.internal.dto.CustomerPreferenceResponse;
import com.minutemart.quickcommerce.customer.internal.dto.UpdatePreferenceRequest;
import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import com.minutemart.quickcommerce.customer.internal.entity.CustomerPreference;
import com.minutemart.quickcommerce.customer.internal.enums.CustomerStatus;
import com.minutemart.quickcommerce.customer.internal.exception.CustomerException;
import com.minutemart.quickcommerce.customer.internal.repository.CustomerPreferenceRepository;
import com.minutemart.quickcommerce.customer.internal.repository.CustomerRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CustomerPreferenceService {

    private final CustomerRepository customerRepository;
    private final CustomerPreferenceRepository customerPreferenceRepository;

    @Transactional(readOnly = true)
    public CustomerPreferenceResponse getPreferences(UUID accountId) {
        Customer customer = customerRepository.findByAccountId(accountId)
                .orElseThrow(CustomerException::customerNotFound);
        ensureActive(customer);

        return customerPreferenceRepository.findByCustomerId(customer.getId())
                .map(CustomerPreferenceResponse::from)
                .orElseGet(CustomerPreferenceResponse::defaults);
    }

    @Transactional
    public CustomerPreferenceResponse updatePreferences(UUID accountId, UpdatePreferenceRequest request) {
        Customer customer = customerRepository.findByAccountIdForUpdate(accountId)
                .orElseThrow(CustomerException::customerNotFound);
        ensureActive(customer);

        Instant now = Instant.now();
        CustomerPreference preference = customerPreferenceRepository.findByCustomerId(customer.getId())
                .map(existing -> {
                    existing.update(
                            request.preferredLanguage(),
                            request.marketingOptIn(),
                            request.dietaryPreferences(),
                            now);
                    return existing;
                })
                .orElseGet(() -> new CustomerPreference(
                        customer.getId(),
                        request.preferredLanguage(),
                        request.marketingOptIn(),
                        request.dietaryPreferences(),
                        now));

        CustomerPreference saved = customerPreferenceRepository.saveAndFlush(preference);
        return CustomerPreferenceResponse.from(saved);
    }

    private static void ensureActive(Customer customer) {
        if (customer.getStatus() != CustomerStatus.ACTIVE) {
            throw CustomerException.customerInactive();
        }
    }
}
