package com.minutemart.quickcommerce.warehouse.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum WarehouseErrorCode implements ErrorCode {
    WAREHOUSE_NOT_FOUND("Warehouse not found."),
    WAREHOUSE_CODE_EXISTS("Warehouse code already exists."),
    WAREHOUSE_TRANSITION_INVALID("Invalid storage location status transition."),
    WAREHOUSE_VERSION_CONFLICT("Warehouse record has changed. Reload before saving."),
    ZONE_NOT_FOUND("Zone not found in this warehouse."),
    BIN_NOT_FOUND("Bin not found in this zone."),
    ZONE_CODE_EXISTS("Zone code already exists in this warehouse."),
    BIN_CODE_EXISTS("Bin code already exists in this zone."),
    STORAGE_PARENT_INACTIVE("Activation requires all parent locations to be active."),
    WAREHOUSE_CAPACITY_EXCEEDED("Total bin capacity exceeds warehouse capacity."),
    STAFF_NOT_FOUND("Staff assignment not found in this warehouse."),
    STAFF_ALREADY_ASSIGNED("Account already assigned to this warehouse."),
    STAFF_ACCOUNT_INELIGIBLE("An active identity account is required."),
    STAFF_TRANSITION_INVALID("Staff assignment already has this status or designation."),
    STAFF_ACCESS_DENIED("An active assignment with the required designation is needed."),
    PURCHASE_ORDER_REASON_REQUIRED("A reason is required to hold or cancel an order."),
    PURCHASE_ORDER_NOT_FOUND("Purchase order not found in this warehouse."),
    PURCHASE_ORDER_KEY_CONFLICT("Idempotency key already used with different order details."),
    PURCHASE_ORDER_DELIVERY_INVALID("Expected delivery must be after order creation."),
    PURCHASE_ORDER_TRANSITION_INVALID("This action is not available for the current purchase order status."),
    PURCHASE_ORDER_SKU_INACTIVE("Review the order before resuming: a SKU is missing or inactive."),
    RECEIPT_NOT_FOUND("Goods receipt not found in this warehouse."),
    RECEIPT_KEY_CONFLICT("Idempotency key already used with different receipt details."),
    RECEIPT_ORDER_INVALID("Only issued or partially received orders can receive goods."),
    RECEIPT_LINE_INVALID("The item does not belong to this purchase order."),
    RECEIPT_BATCH_DUPLICATE("Combine quantities for the same order item and batch."),
    RECEIPT_DATES_INVALID("Check manufacture and expiry dates. Perishable goods require an expiry date."),
    RECEIPT_QUANTITY_INVALID("Received quantity exceeds the remaining order quantity."),
    INSPECTION_NOT_FOUND("Quality inspection not found in this warehouse."),
    INSPECTION_ITEM_INVALID("The batch does not belong to this goods receipt."),
    INSPECTION_ALREADY_RECORDED("A batch can only be inspected once."),
    INSPECTION_QUANTITY_INVALID("Accepted and rejected quantities must account for all received packs."),
    INSPECTION_REASON_REQUIRED("A rejection reason is required for rejected packs."),
    INSPECTION_EXPIRED("Expired packs cannot be accepted."),
    INSPECTION_ORDER_INVALID("This purchase order is not awaiting inspection."),
    PUTAWAY_NOT_FOUND("Putaway not found in this warehouse."),
    PUTAWAY_KEY_CONFLICT("Idempotency key already used for a different putaway."),
    PUTAWAY_BATCH_INVALID("Batch not found in the selected receipt."),
    PUTAWAY_BATCH_EXPIRED("Expired goods cannot be put away."),
    PUTAWAY_QUANTITY_INVALID("Quantity exceeds unallocated accepted packs."),
    PUTAWAY_DUPLICATE_LINE("Combine quantities for the same batch and bin."),
    PUTAWAY_DIMENSIONS_REQUIRED("Add all three packaging dimensions to the catalog SKU first."),
    PUTAWAY_BIN_INVALID("Select an active bin in a compatible active zone of this warehouse."),
    BIN_CAPACITY_EXCEEDED("Occupied volume cannot exceed bin capacity."),
    ZONE_STORAGE_IN_USE("Cannot change the storage type of an occupied zone."),
    RETURN_NOT_FOUND("Supplier return not found in this warehouse."),
    RETURN_KEY_CONFLICT("Return key already used for different details."),
    RETURN_ITEM_INVALID("Select a distinct rejected batch from this receipt."),
    RETURN_QUANTITY_INVALID("Quantity exceeds the remaining return or settlement balance."),
    RETURN_TRANSITION_INVALID("This action is not available for the current return status."),
    RETURN_REPLACEMENT_INVALID("Use an unlinked QC-accepted delivery for the same PO line after dispatch."),
    RETURN_CREDIT_INVALID("Credit must match the outstanding packs at the original INR unit cost."),
    RETURN_CREDIT_DUPLICATE("Credit note already recorded for this return item."),
    WAREHOUSE_PAGE_INVALID("Invalid page or page size. Size must be between 1 and 100.");

    private final String message;

    @Override
    public String message() {
        return message;
    }
}
