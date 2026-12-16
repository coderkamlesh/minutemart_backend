package com.minutemart.quickcommerce.order.internal.service;

import com.minutemart.quickcommerce.order.internal.dto.OrderWork;
import com.minutemart.quickcommerce.order.internal.enums.OrderStatus;
import com.minutemart.quickcommerce.order.internal.enums.PaymentDecision;
import com.minutemart.quickcommerce.order.internal.enums.RefundStatus;
import com.minutemart.quickcommerce.payment.api.PaymentApi.AttemptStatus;
import com.minutemart.quickcommerce.payment.api.PaymentApi.PaymentState;
import com.minutemart.quickcommerce.payment.api.PaymentApi.RefundReason;
import com.minutemart.quickcommerce.payment.api.PaymentApi;
import java.time.Instant;
import java.util.Optional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OrderPayments {
    private final PaymentApi payments;

    PaymentDecision decision(OrderWork work) {
        if (work.status() != OrderStatus.AWAITING_PAYMENT || !work.expiresAt().isAfter(Instant.now())) {
            return PaymentDecision.WAIT;
        }
        var payment = payments.findByOrderId(work.orderId());
        if (payment.isEmpty()) {
            if (work.total().signum() != 0) {
                return PaymentDecision.WAIT;
            }
            var free = payments.startPayment(work.orderId(), work.total(), work.currency(),
                    "free:" + work.orderId(), work.expiresAt());
            return free.status() == AttemptStatus.NO_PAYMENT_REQUIRED ? PaymentDecision.CONFIRM : PaymentDecision.WAIT;
        }
        var state = payment.get();
        var terms = state.terms();
        if (terms.amount().compareTo(work.total()) != 0 || !terms.currency().equals(work.currency())
                || !terms.expiresAt().equals(work.expiresAt())
                || state.refunds().stream().anyMatch(r -> r.reason() == RefundReason.ORDER_REQUEST)) {
            return PaymentDecision.REVERSE;
        }
        boolean free = work.total().signum() == 0 && state.attempts().stream()
                .anyMatch(a -> a.status() == AttemptStatus.NO_PAYMENT_REQUIRED);
        return free || state.acceptedAttemptId().isPresent() ? PaymentDecision.CONFIRM : PaymentDecision.WAIT;
    }

    RefundStatus reconcileRefunds(OrderWork work) {
        Optional<PaymentState> payment = payments.findByOrderId(work.orderId());
        if (payment.isEmpty()) {
            return RefundStatus.NONE;
        }
        var state = payment.get();
        if (work.status() == OrderStatus.RETURNED) {
            if (state.acceptedAttemptId().isEmpty()) {
                return RefundStatus.NONE;
            }
            if (state.refunds().isEmpty()) {
                payments.requestRefund(work.orderId(), "return:" + work.orderId());
                return RefundStatus.PENDING;
            }
            return state.refunds().stream().anyMatch(refund -> !refund.completed())
                    ? RefundStatus.PENDING : RefundStatus.REFUNDED;
        }
        boolean rejected = work.status() == OrderStatus.CANCELLED || work.status() == OrderStatus.EXPIRED;
        if (rejected && state.acceptedAttemptId().isPresent()
                && state.refunds().stream().noneMatch(r -> r.reason() == RefundReason.ORDER_REQUEST)) {
            payments.requestRefund(work.orderId(), "reverse:" + work.orderId());
            return RefundStatus.PENDING;
        }
        if (state.refunds().isEmpty()) {
            return RefundStatus.NONE;
        }
        return state.refunds().stream().anyMatch(r -> !r.completed())
                ? RefundStatus.PENDING : RefundStatus.REFUNDED;
    }
}
