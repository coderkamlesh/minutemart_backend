package com.minutemart.quickcommerce.identity.api;

import java.util.UUID;

public interface DeliveryPartnerAccountApi {
    /** Serialize partner decisions in the calling transaction, including revocation. */
    boolean lockAndCheckActive(UUID accountId);

    /** Change only the delivery partner role. */
    void reconcilePartnerRole(UUID accountId, boolean approved);
}
