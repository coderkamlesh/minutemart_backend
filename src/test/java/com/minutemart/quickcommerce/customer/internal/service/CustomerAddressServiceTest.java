package com.minutemart.quickcommerce.customer.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.customer.api.AddressLabel;
import com.minutemart.quickcommerce.customer.api.CustomerAddressSnapshot;
import com.minutemart.quickcommerce.customer.internal.config.CustomerAddressProperties;
import com.minutemart.quickcommerce.customer.internal.dto.CreateAddressRequest;
import com.minutemart.quickcommerce.customer.internal.dto.CustomerAddressResponse;
import com.minutemart.quickcommerce.customer.internal.dto.UpdateAddressRequest;
import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import com.minutemart.quickcommerce.customer.internal.entity.CustomerAddress;
import com.minutemart.quickcommerce.customer.internal.enums.CustomerErrorCode;
import com.minutemart.quickcommerce.customer.internal.enums.CustomerStatus;
import com.minutemart.quickcommerce.customer.internal.exception.CustomerException;
import com.minutemart.quickcommerce.customer.internal.repository.CustomerAddressRepository;
import com.minutemart.quickcommerce.customer.internal.repository.CustomerRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

class CustomerAddressServiceTest {

    private CustomerRepository customerRepository;
    private CustomerAddressRepository customerAddressRepository;
    private CustomerAddressService service;

    @BeforeEach
    void setUp() {
        customerRepository = mock(CustomerRepository.class);
        customerAddressRepository = mock(CustomerAddressRepository.class);
        service = new CustomerAddressService(
                customerRepository,
                customerAddressRepository,
                new CustomerAddressProperties(15));
    }

    @Test
    void createAddressAutoSetsDefaultForFirstAddress() {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        Customer customer = activeCustomer(accountId, customerId);

        when(customerRepository.findByAccountIdForUpdate(accountId)).thenReturn(Optional.of(customer));
        when(customerAddressRepository.countByCustomerId(customerId)).thenReturn(0L);
        when(customerAddressRepository.saveAndFlush(any(CustomerAddress.class))).thenAnswer(inv -> {
            CustomerAddress saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", addressId);
            return saved;
        });

        CustomerAddressResponse response = service.createAddress(accountId, sampleCreateRequest(false));

        assertThat(response.id()).isEqualTo(addressId);
        assertThat(response.isDefault()).isTrue();
        assertThat(response.countryCode()).isEqualTo("IN");
        verify(customerAddressRepository, never()).findByCustomerIdAndDefaultAddressTrue(any());
    }

    @Test
    void createAddressWithDefaultTrueUnsetsPreviousDefaultBeforeSaving() {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID newAddressId = UUID.randomUUID();
        Customer customer = activeCustomer(accountId, customerId);
        CustomerAddress existingDefault = savedAddress(UUID.randomUUID(), customerId, true);

        when(customerRepository.findByAccountIdForUpdate(accountId)).thenReturn(Optional.of(customer));
        when(customerAddressRepository.countByCustomerId(customerId)).thenReturn(1L);
        when(customerAddressRepository.findByCustomerIdAndDefaultAddressTrue(customerId))
                .thenReturn(Optional.of(existingDefault));
        when(customerAddressRepository.saveAndFlush(any(CustomerAddress.class))).thenAnswer(inv -> {
            CustomerAddress saved = inv.getArgument(0);
            if (saved.getId() == null) {
                ReflectionTestUtils.setField(saved, "id", newAddressId);
            }
            return saved;
        });

        CustomerAddressResponse response = service.createAddress(accountId, sampleCreateRequest(true));

        assertThat(existingDefault.isDefaultAddress()).isFalse();
        assertThat(response.id()).isEqualTo(newAddressId);
        assertThat(response.isDefault()).isTrue();

        InOrder order = inOrder(customerAddressRepository);
        order.verify(customerAddressRepository).saveAndFlush(existingDefault);
        order.verify(customerAddressRepository).saveAndFlush(any(CustomerAddress.class));
    }

    @Test
    void createAddressRejectsWhenLimitExceeded() {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        Customer customer = activeCustomer(accountId, customerId);

        when(customerRepository.findByAccountIdForUpdate(accountId)).thenReturn(Optional.of(customer));
        when(customerAddressRepository.countByCustomerId(customerId)).thenReturn(15L);

        assertThatThrownBy(() -> service.createAddress(accountId, sampleCreateRequest(false)))
                .isInstanceOf(CustomerException.class)
                .satisfies(ex -> {
                    CustomerException ce = (CustomerException) ex;
                    assertThat(ce.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ce.getCode()).isEqualTo(CustomerErrorCode.ADDRESS_LIMIT_EXCEEDED);
                });
    }

    @Test
    void createAddressRejectsInactiveCustomer() {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        Customer customer = activeCustomer(accountId, customerId);
        ReflectionTestUtils.setField(customer, "status", CustomerStatus.SUSPENDED);

        when(customerRepository.findByAccountIdForUpdate(accountId)).thenReturn(Optional.of(customer));

        assertThatThrownBy(() -> service.createAddress(accountId, sampleCreateRequest(false)))
                .isInstanceOf(CustomerException.class)
                .satisfies(ex -> {
                    CustomerException ce = (CustomerException) ex;
                    assertThat(ce.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(ce.getCode()).isEqualTo(CustomerErrorCode.CUSTOMER_INACTIVE);
                });
    }

    @Test
    void updateAddressRejectsUnsettingActiveDefault() {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        Customer customer = activeCustomer(accountId, customerId);
        CustomerAddress existing = savedAddress(addressId, customerId, true);

        when(customerRepository.findByAccountIdForUpdate(accountId)).thenReturn(Optional.of(customer));
        when(customerAddressRepository.findByIdAndCustomerId(addressId, customerId))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.updateAddress(accountId, addressId, sampleUpdateRequest(false)))
                .isInstanceOf(CustomerException.class)
                .satisfies(ex -> {
                    CustomerException ce = (CustomerException) ex;
                    assertThat(ce.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(ce.getCode()).isEqualTo(CustomerErrorCode.CANNOT_UNSET_DEFAULT_ADDRESS);
                });
    }

    @Test
    void setDefaultAddressIsIdempotentWhenAlreadyDefault() {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        Customer customer = activeCustomer(accountId, customerId);
        CustomerAddress existing = savedAddress(addressId, customerId, true);

        when(customerRepository.findByAccountIdForUpdate(accountId)).thenReturn(Optional.of(customer));
        when(customerAddressRepository.findByIdAndCustomerId(addressId, customerId))
                .thenReturn(Optional.of(existing));

        CustomerAddressResponse response = service.setDefaultAddress(accountId, addressId);

        assertThat(response.id()).isEqualTo(addressId);
        assertThat(response.isDefault()).isTrue();
        verify(customerAddressRepository, never()).saveAndFlush(any());
    }

    @Test
    void setDefaultAddressSwitchesDefaultCleanly() {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID oldDefaultId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        Customer customer = activeCustomer(accountId, customerId);
        CustomerAddress oldDefault = savedAddress(oldDefaultId, customerId, true);
        CustomerAddress target = savedAddress(targetId, customerId, false);

        when(customerRepository.findByAccountIdForUpdate(accountId)).thenReturn(Optional.of(customer));
        when(customerAddressRepository.findByIdAndCustomerId(targetId, customerId))
                .thenReturn(Optional.of(target));
        when(customerAddressRepository.findByCustomerIdAndDefaultAddressTrue(customerId))
                .thenReturn(Optional.of(oldDefault));
        when(customerAddressRepository.saveAndFlush(any(CustomerAddress.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        CustomerAddressResponse response = service.setDefaultAddress(accountId, targetId);

        assertThat(oldDefault.isDefaultAddress()).isFalse();
        assertThat(target.isDefaultAddress()).isTrue();
        assertThat(response.id()).isEqualTo(targetId);
        assertThat(response.isDefault()).isTrue();
    }

    @Test
    void deleteDefaultAddressPromotesMostRecentlyUpdatedRemainingAddress() {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID defaultId = UUID.randomUUID();
        UUID fallbackId = UUID.randomUUID();
        Customer customer = activeCustomer(accountId, customerId);
        CustomerAddress currentDefault = savedAddress(defaultId, customerId, true);
        CustomerAddress fallback = savedAddress(fallbackId, customerId, false);

        when(customerRepository.findByAccountIdForUpdate(accountId)).thenReturn(Optional.of(customer));
        when(customerAddressRepository.findByIdAndCustomerId(defaultId, customerId))
                .thenReturn(Optional.of(currentDefault));
        when(customerAddressRepository.findFirstByCustomerIdAndIdNotOrderByUpdatedAtDesc(customerId, defaultId))
                .thenReturn(Optional.of(fallback));
        when(customerAddressRepository.saveAndFlush(fallback)).thenReturn(fallback);

        service.deleteAddress(accountId, defaultId);

        assertThat(fallback.isDefaultAddress()).isTrue();
        InOrder order = inOrder(customerAddressRepository);
        order.verify(customerAddressRepository).delete(currentDefault);
        order.verify(customerAddressRepository).flush();
        order.verify(customerAddressRepository).saveAndFlush(fallback);
    }

    @Test
    void deleteLastAddressSucceedsWithoutPromotion() {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID defaultId = UUID.randomUUID();
        Customer customer = activeCustomer(accountId, customerId);
        CustomerAddress onlyAddress = savedAddress(defaultId, customerId, true);

        when(customerRepository.findByAccountIdForUpdate(accountId)).thenReturn(Optional.of(customer));
        when(customerAddressRepository.findByIdAndCustomerId(defaultId, customerId))
                .thenReturn(Optional.of(onlyAddress));
        when(customerAddressRepository.findFirstByCustomerIdAndIdNotOrderByUpdatedAtDesc(customerId, defaultId))
                .thenReturn(Optional.empty());

        service.deleteAddress(accountId, defaultId);

        verify(customerAddressRepository).delete(onlyAddress);
        verify(customerAddressRepository).flush();
        verify(customerAddressRepository, never()).saveAndFlush(any());
    }

    @Test
    void getAddressThrowsNotFoundWhenOwnedByAnotherCustomer() {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID otherAddressId = UUID.randomUUID();
        Customer customer = activeCustomer(accountId, customerId);

        when(customerRepository.findByAccountId(accountId)).thenReturn(Optional.of(customer));
        when(customerAddressRepository.findByIdAndCustomerId(otherAddressId, customerId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getAddress(accountId, otherAddressId))
                .isInstanceOf(CustomerException.class)
                .satisfies(ex -> {
                    CustomerException ce = (CustomerException) ex;
                    assertThat(ce.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(ce.getCode()).isEqualTo(CustomerErrorCode.ADDRESS_NOT_FOUND);
                });
    }

    @Test
    void apiReadMethodsReturnSnapshots() {
        UUID customerId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        CustomerAddress address = savedAddress(addressId, customerId, true);

        when(customerAddressRepository.findByIdAndCustomerId(addressId, customerId))
                .thenReturn(Optional.of(address));
        when(customerAddressRepository.findByCustomerIdAndDefaultAddressTrue(customerId))
                .thenReturn(Optional.of(address));

        Optional<CustomerAddressSnapshot> byId = service.findAddress(customerId, addressId);
        Optional<CustomerAddressSnapshot> defaultSnapshot = service.findDefaultAddress(customerId);

        assertThat(byId).isPresent();
        assertThat(byId.get().id()).isEqualTo(addressId);
        assertThat(byId.get().customerId()).isEqualTo(customerId);
        assertThat(byId.get().isDefault()).isTrue();
        assertThat(defaultSnapshot).isEqualTo(byId);
    }

    private static Customer activeCustomer(UUID accountId, UUID customerId) {
        Customer customer = new Customer(accountId, "Aarav", "Sharma", LocalDate.of(1998, 5, 14), Instant.now());
        ReflectionTestUtils.setField(customer, "id", customerId);
        return customer;
    }

    private static CustomerAddress savedAddress(UUID addressId, UUID customerId, boolean isDefault) {
        CustomerAddress address = new CustomerAddress(
                customerId,
                AddressLabel.HOME,
                null,
                "Aarav Sharma",
                "9876543210",
                "Flat 402, Green Heights",
                "Sector 62",
                "Near Metro Station",
                "Noida",
                "Uttar Pradesh",
                "201309",
                "IN",
                new BigDecimal("28.627981"),
                new BigDecimal("77.364857"),
                "Ring doorbell twice",
                isDefault,
                Instant.now());
        ReflectionTestUtils.setField(address, "id", addressId);
        return address;
    }

    private static CreateAddressRequest sampleCreateRequest(Boolean isDefault) {
        return CreateAddressRequest.builder()
                .label(AddressLabel.HOME)
                .recipientName("Aarav Sharma")
                .recipientPhone("9876543210")
                .addressLine1("Flat 402, Green Heights")
                .addressLine2("Sector 62")
                .landmark("Near Metro Station")
                .city("Noida")
                .state("Uttar Pradesh")
                .postalCode("201309")
                .latitude(new BigDecimal("28.627981"))
                .longitude(new BigDecimal("77.364857"))
                .deliveryInstructions("Ring doorbell twice")
                .isDefault(isDefault)
                .build();
    }

    private static UpdateAddressRequest sampleUpdateRequest(Boolean isDefault) {
        return UpdateAddressRequest.builder()
                .label(AddressLabel.WORK)
                .recipientName("Aarav Sharma")
                .recipientPhone("9876543210")
                .addressLine1("Tower B, 7th Floor")
                .addressLine2("Cyber Hub")
                .landmark("Opposite Main Gate")
                .city("Gurugram")
                .state("Haryana")
                .postalCode("122002")
                .countryCode("IN")
                .latitude(new BigDecimal("28.494976"))
                .longitude(new BigDecimal("77.089542"))
                .deliveryInstructions("Leave at reception")
                .isDefault(isDefault)
                .build();
    }
}
