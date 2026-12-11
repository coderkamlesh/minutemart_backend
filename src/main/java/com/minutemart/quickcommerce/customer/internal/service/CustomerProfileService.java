package com.minutemart.quickcommerce.customer.internal.service;

import com.minutemart.quickcommerce.customer.internal.dto.CustomerProfileResponse;
import com.minutemart.quickcommerce.customer.internal.dto.UpdateProfileRequest;
import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import com.minutemart.quickcommerce.customer.internal.enums.CustomerStatus;
import com.minutemart.quickcommerce.customer.internal.exception.CustomerException;
import com.minutemart.quickcommerce.customer.internal.repository.CustomerRepository;
import com.minutemart.quickcommerce.shared.media.ExternalMediaUrl;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CustomerProfileService {

    private final CustomerRepository customerRepository;
    private final CustomerProfileImageLifecycle imageLifecycle;

    @Transactional(readOnly = true)
    public CustomerProfileResponse getProfile(UUID accountId) {
        Customer customer = customerRepository.findByAccountId(accountId)
                .orElseThrow(CustomerException::customerNotFound);
        ensureActive(customer);
        return CustomerProfileResponse.from(customer);
    }

    @Transactional
    public CustomerProfileResponse updateProfile(UUID accountId, UpdateProfileRequest request) {
        Customer customer = customerRepository.findByAccountIdForUpdate(accountId)
                .orElseThrow(CustomerException::customerNotFound);
        ensureActive(customer);

        if (!ExternalMediaUrl.isCurrent(request.profileImageUrl(), customer.getProfileImageUrl(),
                customer.getProfileImageAttachmentId() != null)) {
            ExternalMediaUrl.validateReplacement(request.profileImageUrl(), customer.getProfileImageUrl());
            imageLifecycle.retire(customer.getProfileImageAttachmentId());
            imageLifecycle.cancelStaged(accountId);
        }
        customer.updateProfile(
                request.firstName(),
                request.lastName(),
                request.dateOfBirth(),
                request.profileImageUrl(),
                Instant.now());

        Customer saved = customerRepository.saveAndFlush(customer);
        return CustomerProfileResponse.from(saved);
    }

    private static void ensureActive(Customer customer) {
        if (customer.getStatus() != CustomerStatus.ACTIVE) {
            throw CustomerException.customerInactive();
        }
    }
}
