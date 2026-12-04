package com.minutemart.quickcommerce.customer.internal.service;

import com.minutemart.quickcommerce.customer.internal.dto.CompleteRegistrationRequest;
import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import com.minutemart.quickcommerce.customer.internal.repository.CustomerRepository;
import com.minutemart.quickcommerce.identity.api.ConsumerOnboardingApi;
import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import com.minutemart.quickcommerce.identity.api.PendingRegistrationInfo;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class CustomerRegistrationService {

    private final ConsumerOnboardingApi consumerOnboardingApi;
    private final CustomerRepository customerRepository;
    private final TransactionTemplate transactionTemplate;

    public CustomerRegistrationService(
            ConsumerOnboardingApi consumerOnboardingApi,
            CustomerRepository customerRepository,
            TransactionTemplate transactionTemplate) {
        this.consumerOnboardingApi = consumerOnboardingApi;
        this.customerRepository = customerRepository;
        this.transactionTemplate = transactionTemplate;
    }

    public RegistrationCompletionResult completeRegistration(
            CompleteRegistrationRequest request, String ipAddress) {
        // 1. Validate registration credential via identity module API.
        PendingRegistrationInfo pending = consumerOnboardingApi.validateRegistrationToken(
                request.registrationToken());

        // 2. Persist customer profile in a customer-local transaction (recoverable on retry).
        Customer customer = upsertCustomerProfile(
                pending.accountId(),
                request.firstName(),
                request.lastName(),
                request.dateOfBirth());

        // 3. Finalize registration and issue tokens in identity's own transaction.
        IssuedSessionResult session = consumerOnboardingApi.finalizeConsumerRegistration(
                request.registrationToken(),
                request.deviceId(),
                ipAddress);

        return new RegistrationCompletionResult(customer, session);
    }

    private Customer upsertCustomerProfile(
            UUID accountId, String firstName, String lastName, LocalDate dateOfBirth) {
        try {
            return saveOrUpdateInLocalTransaction(accountId, firstName, lastName, dateOfBirth);
        } catch (DataIntegrityViolationException ex) {
            return saveOrUpdateInLocalTransaction(accountId, firstName, lastName, dateOfBirth);
        }
    }

    private Customer saveOrUpdateInLocalTransaction(
            UUID accountId, String firstName, String lastName, LocalDate dateOfBirth) {
        Instant now = Instant.now();
        return transactionTemplate.execute(status -> customerRepository.findByAccountId(accountId)
                .map(existing -> {
                    existing.updateRegistrationDetails(firstName, lastName, dateOfBirth, now);
                    return customerRepository.saveAndFlush(existing);
                })
                .orElseGet(() -> customerRepository.saveAndFlush(
                        new Customer(accountId, firstName, lastName, dateOfBirth, now))));
    }

    public record RegistrationCompletionResult(Customer customer, IssuedSessionResult session) {
    }
}
