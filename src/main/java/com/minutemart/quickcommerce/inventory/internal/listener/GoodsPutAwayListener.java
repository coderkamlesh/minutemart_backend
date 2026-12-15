package com.minutemart.quickcommerce.inventory.internal.listener;

import com.minutemart.quickcommerce.inventory.internal.service.PutawayStockService;
import com.minutemart.quickcommerce.warehouse.events.GoodsPutAwayEvent;
import java.time.Duration;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.modulith.events.IncompleteEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class GoodsPutAwayListener {
    private final PutawayStockService stock;
    private final IncompleteEventPublications publications;

    @ApplicationModuleListener
    public void onPutaway(GoodsPutAwayEvent event) {
        stock.receive(event);
    }

    @Scheduled(fixedDelay = 300_000, initialDelay = 300_000)
    public void recover() {
        publications.resubmitIncompletePublications(ResubmissionOptions.defaults()
                .withMinAge(Duration.ofMinutes(5))
                .withFilter(publication -> publication.getEvent() instanceof GoodsPutAwayEvent));
    }
}
