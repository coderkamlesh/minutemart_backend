package com.minutemart.quickcommerce.payment.internal.service;

import com.minutemart.quickcommerce.payment.api.PaymentApi.RefundReason;
import com.minutemart.quickcommerce.payment.api.PaymentApi.RefundResult;
import com.minutemart.quickcommerce.payment.internal.entity.Payment;
import com.minutemart.quickcommerce.payment.internal.entity.PaymentWebhook;
import com.minutemart.quickcommerce.payment.internal.entity.Refund;
import com.minutemart.quickcommerce.payment.internal.enums.PaymentError;
import com.minutemart.quickcommerce.payment.internal.exception.PaymentException;
import com.minutemart.quickcommerce.payment.internal.repository.PaymentWebhookRepository;
import com.minutemart.quickcommerce.payment.internal.repository.RefundRepository;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class RefundService {
    private final RefundRepository refunds;
    private final PaymentWebhookRepository deliveries;

    RefundResult request(Payment payment, PaymentWebhook capture, String key) {
        String operation = "order:" + key;
        var refund = refunds.findByCaptureId(capture.getId()).orElseGet(() ->
                refunds.save(new Refund(payment, capture, operation, RefundReason.ORDER_REQUEST)));
        if (!refund.getOperationKey().equals(operation)) {
            throw new PaymentException(PaymentError.PAYMENT_CONFLICT);
        }
        return refund.result(capture.getAttemptId());
    }

    void reverse(Payment payment, PaymentWebhook capture, RefundReason reason) {
        refunds.save(new Refund(payment, capture, "reverse:" + capture.getId(), reason));
    }

    Refund forCapture(UUID captureId) {
        return refunds.findByCaptureId(captureId)
                .orElseThrow(() -> new PaymentException(PaymentError.PAYMENT_MISMATCH));
    }

    List<RefundResult> results(UUID paymentId) {
        var rows = refunds.findAllByPaymentIdOrderByCreatedAtAsc(paymentId);
        if (rows.isEmpty()) {
            return List.of();
        }
        var captures = deliveries.findAllById(rows.stream().map(Refund::getCaptureId).toList());
        var attempts = captures.stream().collect(Collectors.toMap(PaymentWebhook::getId, PaymentWebhook::getAttemptId));
        return rows.stream().map(row -> row.result(attempts.get(row.getCaptureId()))).toList();
    }
}
