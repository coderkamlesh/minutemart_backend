package com.minutemart.quickcommerce.payment.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum PaymentError implements ErrorCode {
    PAYMENT_INVALID("Invalid payment request."),
    PAYMENT_CONFLICT("Payment details or operation conflict."),
    PAYMENT_EXPIRED("The order reservation deadline has passed."),
    PAYMENT_UNRESOLVED("Resolve the existing attempt before retrying."),
    PAYMENT_MISMATCH("Provider outcome does not match the payment.");

    private final String message;

    @Override
    public String message() {
        return message;
    }
}
