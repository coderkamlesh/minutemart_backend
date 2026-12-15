package com.minutemart.quickcommerce.store.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum DarkStoreErrorCode implements ErrorCode {
    STORE_NOT_FOUND("Dark store not found."),
    STORE_CODE_EXISTS("Dark store code already exists."),
    STORE_TRANSITION_INVALID("Invalid storage location status transition."),
    STORE_VERSION_CONFLICT("Dark store record has changed. Reload before saving."),
    REPLENISHMENT_WAREHOUSE_INACTIVE("An active replenishment warehouse is required."),
    ZONE_NOT_FOUND("Zone not found in this store."),
    BIN_NOT_FOUND("Bin not found in this zone."),
    ZONE_CODE_EXISTS("Zone code already exists in this store."),
    BIN_CODE_EXISTS("Bin code already exists in this zone."),
    STORAGE_PARENT_INACTIVE("Activation requires active parent locations."),
    STORE_CAPACITY_EXCEEDED("Total bin capacity exceeds store capacity."),
    BIN_CAPACITY_EXCEEDED("Bin capacity cannot be less than occupied volume."),
    BIN_OCCUPIED("Relocate stock before deactivating this bin."),
    ZONE_STORAGE_IN_USE("Relocate stock before deactivating this zone or changing its storage type."),
    STAFF_NOT_FOUND("Staff assignment not found in this store."),
    STAFF_ALREADY_ASSIGNED("Account already assigned to this store."),
    STAFF_ACCOUNT_INELIGIBLE("An active identity account is required."),
    STAFF_TRANSITION_INVALID("Staff assignment already has this status or designation."),
    STAFF_ACCESS_DENIED("An active assignment with the required designation is needed."),
    STORE_WINDOW_INVALID("Use whole seconds and times consistent with the selected window mode."),
    STORE_WEEK_INVALID("Supply every weekday exactly once."),
    STORE_WEEK_REQUIRED("Configure all seven weekdays first."),
    STORE_HOURS_OVERLAP("An overnight window overlaps the next opening."),
    STORE_EXCEPTION_NOT_FOUND("No schedule exception exists for this date."),
    STORE_DATE_INVALID("Use a current or future store-local date through year 9999."),
    ORDER_INTAKE_INVALID("Order intake must change and the store must be active."),
    ASSORTMENT_NOT_FOUND("SKU not found in this store's assortment."),
    ASSORTMENT_EXISTS("SKU already assigned to this store. Relist the existing entry if needed."),
    ASSORTMENT_SKU_INACTIVE("Listing requires an active catalog SKU."),
    ASSORTMENT_STORAGE_UNAVAILABLE("Listing requires a compatible active bin, zone and store."),
    ASSORTMENT_LEVELS_INVALID("Pack levels must be nonnegative. Listed SKUs require reorder below maximum."),
    ASSORTMENT_TRANSITION_INVALID("Listing state must change and relisting requires reorder below maximum."),
    REPLENISHMENT_NOT_FOUND("Replenishment request not found in this store."),
    REPLENISHMENT_KEY_CONFLICT("Idempotency key already used with a different request."),
    REPLENISHMENT_VERSION_CONFLICT("Replenishment request changed. Reload before saving."),
    REPLENISHMENT_TRANSITION_INVALID("This action is not allowed in the current request status."),
    REPLENISHMENT_SOURCE_CHANGED("The source warehouse changed. Cancel this draft and create a new request."),
    REPLENISHMENT_DUPLICATE_SKU("Combine quantities for duplicate SKUs into one line."),
    REPLENISHMENT_SKU_INELIGIBLE("Every requested SKU must be listed, active and have compatible active storage."),
    REPLENISHMENT_STORAGE_CHANGED("SKU storage requirements changed. Revise the draft before submitting."),
    REPLENISHMENT_REVIEW_LINES_INVALID("Review every request item exactly once."),
    REPLENISHMENT_QUANTITY_INVALID("Approved packs must be between zero and the requested quantity."),
    REPLENISHMENT_REASON_REQUIRED("Provide a reason for each shortfall or rejected line."),
    STORE_PAGE_INVALID("Invalid page or page size. Size must be between 1 and 100.");

    private final String message;

    @Override
    public String message() {
        return message;
    }
}
