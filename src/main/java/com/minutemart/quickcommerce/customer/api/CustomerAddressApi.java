package com.minutemart.quickcommerce.customer.api;

import java.util.Optional;
import java.util.UUID;

public interface CustomerAddressApi {

    Optional<CustomerAddressSnapshot> findAddress(UUID customerId, UUID addressId);

    Optional<CustomerAddressSnapshot> findDefaultAddress(UUID customerId);
}
