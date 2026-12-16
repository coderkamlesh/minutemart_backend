package com.minutemart.quickcommerce.notification.internal.service;

import com.minutemart.quickcommerce.notification.internal.entity.NotificationMessage;
import com.minutemart.quickcommerce.notification.internal.enums.NotificationStatus;
import com.minutemart.quickcommerce.notification.internal.repository.NotificationMessageRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class NotificationDispatch {
    private final NotificationMessageRepository messages;
    private final NotificationSender sender;

    @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
    @Transactional
    public void dispatchDue() {
        var now = Instant.now();
        messages.findTop50ByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAt(NotificationStatus.PENDING, now)
                .forEach(message -> attempt(message, now));
    }

    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void purge() {
        messages.deleteOlderThan(List.of(NotificationStatus.SENT, NotificationStatus.ABANDONED),
                Instant.now().minus(90, ChronoUnit.DAYS));
    }

    private void attempt(NotificationMessage message, Instant now) {
        try {
            sender.send(message);
            message.sent(now);
        } catch (RuntimeException failure) {
            message.retry(now);
        }
    }
}
