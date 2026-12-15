package com.minutemart.quickcommerce.identity.api;

import java.util.UUID;

public interface WarehouseStaffAccountApi {
    /** Serialize eligibility and role decisions for one account in the caller's transaction. */
    boolean lockAndCheckActive(UUID accountId);

    /** Reconcile only the two warehouse claims; other account roles are unaffected. */
    void reconcileWarehouseRoles(UUID accountId, boolean manager, boolean staff);
}
