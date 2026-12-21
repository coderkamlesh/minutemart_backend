package com.minutemart.quickcommerce.payment.internal.gateway;

import com.minutemart.quickcommerce.payment.internal.dto.GatewayPayment;
import com.minutemart.quickcommerce.payment.internal.dto.GatewayRefund;
import java.util.UUID;

/** Implementations must use attempt and refund IDs as stable provider operation keys. */
public interface PaymentGateway {
    enum ChargeStatus { PENDING, CAPTURED, FAILED }
    enum RefundStatus { PENDING, SUCCEEDED, FAILED }

    record Charge(String reference, ChargeStatus status, String captureReference) {}
    record Reversal(String reference, RefundStatus status) {}

    String provider();
    Charge createPayment(GatewayPayment payment);
    Charge getPaymentStatus(UUID attemptId);
    boolean verifyWebhook(byte[] rawBody, String signature);
    Reversal createRefund(GatewayRefund refund);
    Reversal getRefundStatus(UUID refundId);
}
