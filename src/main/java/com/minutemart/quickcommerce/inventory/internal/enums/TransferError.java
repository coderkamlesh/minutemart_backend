package com.minutemart.quickcommerce.inventory.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum TransferError implements ErrorCode {
    STOCK_CONFLICT("Stock or workflow changed. Reload or recount before retrying."),
    STOCK_INVALID("Invalid stock scope, quantity or state transition."),
    STOCK_REVIEW("A different manager must review this operation."),
    STOCK_UNAVAILABLE("Insufficient eligible stock or bin capacity."),
    DEMAND_CHANGED("Demand changed. Refresh the suggestion."),
    RESERVATION_CONFLICT("Reservation conflicts with this order or has expired."),
    TRANSFER_PAGE_INVALID("Use a nonnegative page and size between 1 and 100."),
    TRANSFER_NOT_FOUND("Transfer or shipment not found at this location."),
    TRANSFER_STALE("Transfer changed. Reload before saving."),
    TRANSFER_CONFLICT("Idempotency key already used with different details."),
    TRANSFER_INVALID_LINES("Provide distinct lines belonging to this transfer and shipment."),
    TRANSFER_INVALID_QUANTITY("Quantities must be positive and cannot exceed outstanding packs."),
    TRANSFER_UNAVAILABLE("Storage or stock is no longer eligible. Reallocate before dispatch."),
    TRANSFER_EXPIRED("Expired packs cannot be accepted as good stock."),
    TRANSFER_REASON("A reason is required for damage or shortage."),
    TRANSFER_INVALID_STATE("Action is incompatible with the current transfer state.");

    private final String message;

    @Override
    public String message() {
        return message;
    }
}
