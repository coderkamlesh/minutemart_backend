package com.minutemart.quickcommerce.identity.api;

import java.util.UUID;

public interface StoreStaffAccountApi {
    /** Serialize eligibility and role decisions for one account in the caller's transaction. */
    boolean lockAndCheckActive(UUID accountId);

    /** Reconcile only the two store claims; other account roles are unaffected. */
    void reconcileStoreRoles(UUID accountId, boolean manager, boolean staff);
}
