package com.minutemart.quickcommerce.customer.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.customer.internal.dto.CustomerPreferenceResponse;
import com.minutemart.quickcommerce.customer.internal.dto.UpdatePreferenceRequest;
import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import com.minutemart.quickcommerce.customer.internal.entity.CustomerPreference;
import com.minutemart.quickcommerce.customer.internal.enums.CustomerErrorCode;
import com.minutemart.quickcommerce.customer.internal.enums.CustomerStatus;
import com.minutemart.quickcommerce.customer.internal.enums.DietaryPreference;
import com.minutemart.quickcommerce.customer.internal.exception.CustomerException;
import com.minutemart.quickcommerce.customer.internal.repository.CustomerPreferenceRepository;
import com.minutemart.quickcommerce.customer.internal.repository.CustomerRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

class CustomerPreferenceServiceTest {

    private CustomerRepository customerRepository;
    private CustomerPreferenceRepository customerPreferenceRepository;
    private CustomerPreferenceService service;

    @BeforeEach
    void setUp() {
        customerRepository = mock(CustomerRepository.class);
        customerPreferenceRepository = mock(CustomerPreferenceRepository.class);
        service = new CustomerPreferenceService(customerRepository, customerPreferenceRepository);
    }

    @Test
    void getPreferencesReturnsDefaultsWhenNoRowExists() {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        Customer customer = activeCustomer(accountId, customerId);

        when(customerRepository.findByAccountId(accountId)).thenReturn(Optional.of(customer));
        when(customerPreferenceRepository.findByCustomerId(customerId)).thenReturn(Optional.empty());

        CustomerPreferenceResponse response = service.getPreferences(accountId);

        assertThat(response.preferredLanguage()).isEqualTo("en");
        assertThat(response.marketingOptIn()).isFalse();
        assertThat(response.dietaryPreferences()).isEmpty();
        assertThat(response.updatedAt()).isNull();
    }

    @Test
    void updatePreferencesCreatesRowAndDeduplicatesDietaryPreferences() {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        Customer customer = activeCustomer(accountId, customerId);

        when(customerRepository.findByAccountIdForUpdate(accountId)).thenReturn(Optional.of(customer));
        when(customerPreferenceRepository.findByCustomerId(customerId)).thenReturn(Optional.empty());
        when(customerPreferenceRepository.saveAndFlush(any(CustomerPreference.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        UpdatePreferenceRequest request = new UpdatePreferenceRequest(
                "hi",
                true,
                List.of(DietaryPreference.VEG, DietaryPreference.JAIN, DietaryPreference.VEG));

        CustomerPreferenceResponse response = service.updatePreferences(accountId, request);

        assertThat(response.preferredLanguage()).isEqualTo("hi");
        assertThat(response.marketingOptIn()).isTrue();
        assertThat(response.dietaryPreferences())
                .containsExactly(DietaryPreference.VEG, DietaryPreference.JAIN);
        assertThat(response.updatedAt()).isNotNull();
    }

    @Test
    void updatePreferencesUpdatesExistingRow() {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        Customer customer = activeCustomer(accountId, customerId);
        CustomerPreference existing = new CustomerPreference(
                customerId, "en", false, List.of(DietaryPreference.VEG), Instant.now());

        when(customerRepository.findByAccountIdForUpdate(accountId)).thenReturn(Optional.of(customer));
        when(customerPreferenceRepository.findByCustomerId(customerId)).thenReturn(Optional.of(existing));
        when(customerPreferenceRepository.saveAndFlush(existing)).thenReturn(existing);

        UpdatePreferenceRequest request = new UpdatePreferenceRequest(
                "en-IN", true, List.of(DietaryPreference.VEGAN, DietaryPreference.GLUTEN_FREE));

        CustomerPreferenceResponse response = service.updatePreferences(accountId, request);

        assertThat(response.preferredLanguage()).isEqualTo("en-IN");
        assertThat(response.marketingOptIn()).isTrue();
        assertThat(response.dietaryPreferences())
                .containsExactly(DietaryPreference.VEGAN, DietaryPreference.GLUTEN_FREE);
    }

    @Test
    void getPreferencesRejectsInactiveCustomer() {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        Customer customer = activeCustomer(accountId, customerId);
        ReflectionTestUtils.setField(customer, "status", CustomerStatus.SUSPENDED);

        when(customerRepository.findByAccountId(accountId)).thenReturn(Optional.of(customer));

        assertThatThrownBy(() -> service.getPreferences(accountId))
                .isInstanceOf(CustomerException.class)
                .satisfies(ex -> {
                    CustomerException ce = (CustomerException) ex;
                    assertThat(ce.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(ce.getCode()).isEqualTo(CustomerErrorCode.CUSTOMER_INACTIVE);
                });
    }

    private static Customer activeCustomer(UUID accountId, UUID customerId) {
        Customer customer = new Customer(accountId, "Aarav", "Sharma", LocalDate.of(1998, 5, 14), Instant.now());
        ReflectionTestUtils.setField(customer, "id", customerId);
        return customer;
    }
}
