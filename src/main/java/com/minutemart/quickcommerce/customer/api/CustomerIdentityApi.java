package com.minutemart.quickcommerce.customer.api;

import java.util.Optional;
import java.util.UUID;

/** Resolves an authenticated account to its active customer profile. */
public interface CustomerIdentityApi {

    /** Empty when no active customer exists for the account. */
    Optional<UUID> findActiveCustomerIdByAccountId(UUID accountId);
}
