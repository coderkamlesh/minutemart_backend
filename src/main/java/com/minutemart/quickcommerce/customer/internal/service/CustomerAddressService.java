package com.minutemart.quickcommerce.customer.internal.service;

import com.minutemart.quickcommerce.customer.api.CustomerAddressApi;
import com.minutemart.quickcommerce.customer.api.CustomerAddressSnapshot;
import com.minutemart.quickcommerce.customer.internal.config.CustomerAddressProperties;
import com.minutemart.quickcommerce.customer.internal.dto.CreateAddressRequest;
import com.minutemart.quickcommerce.customer.internal.dto.CustomerAddressResponse;
import com.minutemart.quickcommerce.customer.internal.dto.UpdateAddressRequest;
import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import com.minutemart.quickcommerce.customer.internal.entity.CustomerAddress;
import com.minutemart.quickcommerce.customer.internal.enums.CustomerStatus;
import com.minutemart.quickcommerce.customer.internal.exception.CustomerException;
import com.minutemart.quickcommerce.customer.internal.repository.CustomerAddressRepository;
import com.minutemart.quickcommerce.customer.internal.repository.CustomerRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CustomerAddressService implements CustomerAddressApi {

    private final CustomerRepository customerRepository;
    private final CustomerAddressRepository customerAddressRepository;
    private final CustomerAddressProperties properties;

    @Transactional
    public CustomerAddressResponse createAddress(UUID accountId, CreateAddressRequest request) {
        Customer customer = lockActiveCustomer(accountId);
        long existingCount = customerAddressRepository.countByCustomerId(customer.getId());
        if (existingCount >= properties.maxPerCustomer()) {
            throw CustomerException.addressLimitExceeded();
        }

        Instant now = Instant.now();
        boolean makeDefault = existingCount == 0 || Boolean.TRUE.equals(request.isDefault());
        if (makeDefault && existingCount > 0) {
            unsetExistingDefault(customer.getId(), now);
        }

        CustomerAddress address = new CustomerAddress(
                customer.getId(),
                request.label(),
                request.customLabel(),
                request.recipientName(),
                request.recipientPhone(),
                request.addressLine1(),
                request.addressLine2(),
                request.landmark(),
                request.city(),
                request.state(),
                request.postalCode(),
                request.countryCode(),
                request.latitude(),
                request.longitude(),
                request.deliveryInstructions(),
                makeDefault,
                now);

        CustomerAddress saved = customerAddressRepository.saveAndFlush(address);
        return CustomerAddressResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<CustomerAddressResponse> listAddresses(UUID accountId) {
        Customer customer = loadActiveCustomer(accountId);
        return customerAddressRepository
                .findAllByCustomerIdOrderByDefaultAddressDescUpdatedAtDesc(customer.getId())
                .stream()
                .map(CustomerAddressResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public CustomerAddressResponse getAddress(UUID accountId, UUID addressId) {
        Customer customer = loadActiveCustomer(accountId);
        CustomerAddress address = customerAddressRepository
                .findByIdAndCustomerId(addressId, customer.getId())
                .orElseThrow(CustomerException::addressNotFound);
        return CustomerAddressResponse.from(address);
    }

    @Transactional
    public CustomerAddressResponse updateAddress(UUID accountId, UUID addressId, UpdateAddressRequest request) {
        Customer customer = lockActiveCustomer(accountId);
        CustomerAddress address = customerAddressRepository
                .findByIdAndCustomerId(addressId, customer.getId())
                .orElseThrow(CustomerException::addressNotFound);

        if (Boolean.FALSE.equals(request.isDefault()) && address.isDefaultAddress()) {
            throw CustomerException.cannotUnsetDefaultAddress();
        }

        Instant now = Instant.now();
        address.updateDetails(
                request.label(),
                request.customLabel(),
                request.recipientName(),
                request.recipientPhone(),
                request.addressLine1(),
                request.addressLine2(),
                request.landmark(),
                request.city(),
                request.state(),
                request.postalCode(),
                request.countryCode(),
                request.latitude(),
                request.longitude(),
                request.deliveryInstructions(),
                now);

        if (Boolean.TRUE.equals(request.isDefault()) && !address.isDefaultAddress()) {
            unsetExistingDefault(customer.getId(), now);
            address.markAsDefault(now);
        }

        CustomerAddress saved = customerAddressRepository.saveAndFlush(address);
        return CustomerAddressResponse.from(saved);
    }

    @Transactional
    public CustomerAddressResponse setDefaultAddress(UUID accountId, UUID addressId) {
        Customer customer = lockActiveCustomer(accountId);
        CustomerAddress target = customerAddressRepository
                .findByIdAndCustomerId(addressId, customer.getId())
                .orElseThrow(CustomerException::addressNotFound);

        if (target.isDefaultAddress()) {
            return CustomerAddressResponse.from(target);
        }

        Instant now = Instant.now();
        unsetExistingDefault(customer.getId(), now);
        target.markAsDefault(now);

        CustomerAddress saved = customerAddressRepository.saveAndFlush(target);
        return CustomerAddressResponse.from(saved);
    }

    @Transactional
    public void deleteAddress(UUID accountId, UUID addressId) {
        Customer customer = lockActiveCustomer(accountId);
        CustomerAddress target = customerAddressRepository
                .findByIdAndCustomerId(addressId, customer.getId())
                .orElseThrow(CustomerException::addressNotFound);

        boolean wasDefault = target.isDefaultAddress();
        customerAddressRepository.delete(target);
        customerAddressRepository.flush();

        if (wasDefault) {
            customerAddressRepository
                    .findFirstByCustomerIdAndIdNotOrderByUpdatedAtDesc(customer.getId(), target.getId())
                    .ifPresent(next -> {
                        next.markAsDefault(Instant.now());
                        customerAddressRepository.saveAndFlush(next);
                    });
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CustomerAddressSnapshot> findAddress(UUID customerId, UUID addressId) {
        return customerAddressRepository
                .findByIdAndCustomerId(addressId, customerId)
                .map(CustomerAddress::toSnapshot);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CustomerAddressSnapshot> findDefaultAddress(UUID customerId) {
        return customerAddressRepository
                .findByCustomerIdAndDefaultAddressTrue(customerId)
                .map(CustomerAddress::toSnapshot);
    }

    private Customer loadActiveCustomer(UUID accountId) {
        Customer customer = customerRepository.findByAccountId(accountId)
                .orElseThrow(CustomerException::customerNotFound);
        ensureActive(customer);
        return customer;
    }

    private Customer lockActiveCustomer(UUID accountId) {
        Customer customer = customerRepository.findByAccountIdForUpdate(accountId)
                .orElseThrow(CustomerException::customerNotFound);
        ensureActive(customer);
        return customer;
    }

    private static void ensureActive(Customer customer) {
        if (customer.getStatus() != CustomerStatus.ACTIVE) {
            throw CustomerException.customerInactive();
        }
    }

    private void unsetExistingDefault(UUID customerId, Instant now) {
        customerAddressRepository.findByCustomerIdAndDefaultAddressTrue(customerId)
                .ifPresent(existing -> {
                    existing.unmarkDefault(now);
                    customerAddressRepository.saveAndFlush(existing);
                });
    }
}
