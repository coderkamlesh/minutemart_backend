package com.minutemart.quickcommerce.customer.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.customer.internal.dto.CustomerProfileResponse;
import com.minutemart.quickcommerce.customer.internal.dto.UpdateProfileRequest;
import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import com.minutemart.quickcommerce.customer.internal.enums.CustomerErrorCode;
import com.minutemart.quickcommerce.customer.internal.enums.CustomerStatus;
import com.minutemart.quickcommerce.customer.internal.exception.CustomerException;
import com.minutemart.quickcommerce.customer.internal.repository.CustomerRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

class CustomerProfileServiceTest {

    private CustomerRepository customerRepository;
    private CustomerProfileService service;

    @BeforeEach
    void setUp() {
        customerRepository = mock(CustomerRepository.class);
        service = new CustomerProfileService(customerRepository, mock(CustomerProfileImageLifecycle.class));
    }

    @Test
    void getProfileReturnsActiveCustomerDetails() {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        Customer customer = activeCustomer(accountId, customerId);
        when(customerRepository.findByAccountId(accountId)).thenReturn(Optional.of(customer));

        CustomerProfileResponse response = service.getProfile(accountId);

        assertThat(response.customerId()).isEqualTo(customerId);
        assertThat(response.accountId()).isEqualTo(accountId);
        assertThat(response.firstName()).isEqualTo("Aarav");
        assertThat(response.status()).isEqualTo(CustomerStatus.ACTIVE);
    }

    @Test
    void getProfileThrowsWhenCustomerNotFound() {
        UUID accountId = UUID.randomUUID();
        when(customerRepository.findByAccountId(accountId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getProfile(accountId))
                .isInstanceOf(CustomerException.class)
                .satisfies(ex -> {
                    CustomerException ce = (CustomerException) ex;
                    assertThat(ce.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(ce.getCode()).isEqualTo(CustomerErrorCode.CUSTOMER_NOT_FOUND);
                });
    }

    @Test
    void updateProfileUpdatesFieldsAndNormalizesBlanks() {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        Customer customer = activeCustomer(accountId, customerId);

        when(customerRepository.findByAccountIdForUpdate(accountId)).thenReturn(Optional.of(customer));
        when(customerRepository.saveAndFlush(customer)).thenReturn(customer);

        UpdateProfileRequest request = new UpdateProfileRequest(
                "  Priya  ",
                "   ",
                LocalDate.of(1999, 8, 20),
                "https://cdn.minutemart.in/avatars/priya.png");

        CustomerProfileResponse response = service.updateProfile(accountId, request);

        assertThat(response.firstName()).isEqualTo("Priya");
        assertThat(response.lastName()).isNull();
        assertThat(response.dateOfBirth()).isEqualTo(LocalDate.of(1999, 8, 20));
        assertThat(response.profileImageUrl()).isEqualTo("https://cdn.minutemart.in/avatars/priya.png");
    }

    @Test
    void updateProfileRejectsInactiveCustomer() {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        Customer customer = activeCustomer(accountId, customerId);
        ReflectionTestUtils.setField(customer, "status", CustomerStatus.INACTIVE);

        when(customerRepository.findByAccountIdForUpdate(accountId)).thenReturn(Optional.of(customer));

        UpdateProfileRequest request = new UpdateProfileRequest(
                "Priya", "Verma", LocalDate.of(1999, 8, 20), null);

        assertThatThrownBy(() -> service.updateProfile(accountId, request))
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
