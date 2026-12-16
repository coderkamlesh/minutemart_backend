package com.minutemart.quickcommerce.notification.internal.listener;

import com.minutemart.quickcommerce.fulfillment.events.PackageReady;
import com.minutemart.quickcommerce.notification.internal.enums.NotificationMilestone;
import com.minutemart.quickcommerce.notification.internal.service.NotificationIntake;
import com.minutemart.quickcommerce.order.events.OrderConfirmed;
import com.minutemart.quickcommerce.payment.events.PaymentRefunded;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OrderMilestones {
    private final NotificationIntake intake;

    @ApplicationModuleListener
    public void confirmed(OrderConfirmed event) {
        intake.record(event.orderId(), NotificationMilestone.ORDER_CONFIRMED);
    }

    @ApplicationModuleListener
    public void ready(PackageReady event) {
        intake.record(event.orderId(), NotificationMilestone.ORDER_READY);
    }

    @ApplicationModuleListener
    public void refunded(PaymentRefunded event) {
        intake.record(event.orderId(), NotificationMilestone.REFUND_COMPLETED);
    }
}
