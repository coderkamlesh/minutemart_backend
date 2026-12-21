package com.minutemart.quickcommerce.order.internal.service;

import com.minutemart.quickcommerce.order.internal.enums.OrderError;
import com.minutemart.quickcommerce.order.internal.enums.OrderStatus;
import com.minutemart.quickcommerce.order.internal.exception.OrderException;
import com.minutemart.quickcommerce.payment.api.MockPaymentApi;
import com.minutemart.quickcommerce.payment.api.PaymentApi;
import com.minutemart.quickcommerce.payment.api.PaymentInitiationApi;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("(dev | test) & !prod & !production")
@RequiredArgsConstructor
public class OrderPaymentService {
    private final CheckoutService checkout;
    private final PaymentInitiationApi initiation;
    private final PaymentApi payments;
    private final MockPaymentApi simulation;

    public PaymentInitiationApi.Started start(UUID accountId, UUID orderId, String operationKey) {
        var order = checkout.paymentOrder(accountId, orderId);
        if (order.status() != OrderStatus.AWAITING_PAYMENT || !order.expiresAt().isAfter(Instant.now())
                || order.total().signum() <= 0) {
            throw new OrderException(OrderError.ORDER_NOT_PAYABLE);
        }
        var terms = new PaymentApi.PaymentTerms(order.total(), order.currency(), order.expiresAt());
        return initiation.initiate(orderId, terms, operationKey);
    }

    public PaymentApi.PaymentState status(UUID accountId, UUID orderId) {
        checkout.paymentOrder(accountId, orderId);
        return payments.findByOrderId(orderId).orElseThrow(() -> new OrderException(OrderError.ORDER_NOT_FOUND));
    }

    public MockPaymentApi.Simulation simulate(UUID accountId, UUID orderId, UUID attemptId,
                                              MockPaymentApi.Scenario scenario, UUID refundId) {
        checkout.paymentOrder(accountId, orderId);
        return simulation.simulate(orderId, attemptId, scenario, refundId);
    }
}
