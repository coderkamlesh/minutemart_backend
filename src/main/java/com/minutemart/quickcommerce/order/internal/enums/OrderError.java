package com.minutemart.quickcommerce.order.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum OrderError implements ErrorCode {
    ORDER_NOT_FOUND("Order or active customer not found."),
    CHECKOUT_KEY_CONFLICT("Checkout key already used for a different request."),
    CART_ALREADY_ORDERED("This cart revision has already been submitted."),
    ORDER_NOT_PAYABLE("Only an unexpired order awaiting payment can start a paid attempt."),
    CANCELLATION_CLOSED("Order can no longer be cancelled."),
    QUOTE_CHANGED("Refresh the cart and accept the latest quote.");

    private final String message;

    @Override
    public String message() {
        return message;
    }
}
