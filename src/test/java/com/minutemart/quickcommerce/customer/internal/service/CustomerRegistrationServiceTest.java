package com.minutemart.quickcommerce.customer.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.customer.internal.dto.CompleteRegistrationRequest;
import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import com.minutemart.quickcommerce.customer.internal.repository.CustomerRepository;
import com.minutemart.quickcommerce.identity.api.ConsumerOnboardingApi;
import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import com.minutemart.quickcommerce.identity.api.PendingRegistrationInfo;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

class CustomerRegistrationServiceTest {

    private ConsumerOnboardingApi consumerOnboardingApi;
    private CustomerRepository customerRepository;
    private CustomerRegistrationService service;

    @BeforeEach
    void setUp() {
        consumerOnboardingApi = mock(ConsumerOnboardingApi.class);
        customerRepository = mock(CustomerRepository.class);
        service = new CustomerRegistrationService(
                consumerOnboardingApi,
                customerRepository,
                passThroughTransactionTemplate());
    }

    @Test
    void completeRegistrationCreatesCustomerProfileAndFinalizesIdentity() {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        CompleteRegistrationRequest request = new CompleteRegistrationRequest(
                "raw-reg-token", "Aarav", "Sharma", LocalDate.of(1998, 5, 14), "web");
        IssuedSessionResult issued = new IssuedSessionResult(accountId, "jwt-access", 600, "mm_refresh=abc");

        when(consumerOnboardingApi.validateRegistrationToken("raw-reg-token"))
                .thenReturn(new PendingRegistrationInfo(accountId, "+919876543210"));
        when(customerRepository.findByAccountIdForUpdate(accountId)).thenReturn(Optional.empty());
        when(customerRepository.saveAndFlush(any(Customer.class))).thenAnswer(inv -> {
            Customer saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", customerId);
            return saved;
        });
        when(consumerOnboardingApi.finalizeConsumerRegistration("raw-reg-token", "web", "127.0.0.1"))
                .thenReturn(issued);

        CustomerRegistrationService.RegistrationCompletionResult result =
                service.completeRegistration(request, "127.0.0.1");

        assertThat(result.customer().getId()).isEqualTo(customerId);
        assertThat(result.customer().getFirstName()).isEqualTo("Aarav");
        assertThat(result.customer().getLastName()).isEqualTo("Sharma");
        assertThat(result.session()).isEqualTo(issued);
        verify(consumerOnboardingApi).finalizeConsumerRegistration("raw-reg-token", "web", "127.0.0.1");
    }

    @Test
    void completeRegistrationRecoversIdempotentlyWhenCustomerProfileAlreadyExists() {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        Customer existing = new Customer(accountId, "Old", "Name", LocalDate.of(1995, 1, 1), Instant.now());
        ReflectionTestUtils.setField(existing, "id", customerId);

        CompleteRegistrationRequest request = new CompleteRegistrationRequest(
                "raw-reg-token", "Priya", "   ", LocalDate.of(1999, 8, 20), "web");
        IssuedSessionResult issued = new IssuedSessionResult(accountId, "jwt-access", 600, "mm_refresh=abc");

        when(consumerOnboardingApi.validateRegistrationToken("raw-reg-token"))
                .thenReturn(new PendingRegistrationInfo(accountId, "+919876543210"));
        when(customerRepository.findByAccountIdForUpdate(accountId)).thenReturn(Optional.of(existing));
        when(customerRepository.saveAndFlush(existing)).thenReturn(existing);
        when(consumerOnboardingApi.finalizeConsumerRegistration("raw-reg-token", "web", "127.0.0.1"))
                .thenReturn(issued);

        CustomerRegistrationService.RegistrationCompletionResult result =
                service.completeRegistration(request, "127.0.0.1");

        assertThat(result.customer().getId()).isEqualTo(customerId);
        assertThat(result.customer().getFirstName()).isEqualTo("Priya");
        assertThat(result.customer().getLastName()).isNull();
        assertThat(result.customer().getDateOfBirth()).isEqualTo(LocalDate.of(1999, 8, 20));
    }

    private static TransactionTemplate passThroughTransactionTemplate() {
        return new TransactionTemplate() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                return action.doInTransaction(new SimpleTransactionStatus());
            }
        };
    }
}
