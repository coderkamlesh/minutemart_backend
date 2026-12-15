package com.minutemart.quickcommerce.inventory.internal.listener;

import com.minutemart.quickcommerce.inventory.internal.dto.TransferDispatchedEvent;
import com.minutemart.quickcommerce.inventory.internal.service.TransferCreationService;
import com.minutemart.quickcommerce.store.events.ReplenishmentRequestApprovedEvent;
import com.minutemart.quickcommerce.warehouse.api.WarehouseTransferApi;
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
class TransferEventListener {
    private final TransferCreationService creation;
    private final WarehouseTransferApi warehouse;
    private final IncompleteEventPublications publications;

    @ApplicationModuleListener
    public void approved(ReplenishmentRequestApprovedEvent event) {
        creation.receive(event);
    }

    @ApplicationModuleListener
    public void dispatched(TransferDispatchedEvent event) {
        warehouse.releaseSpace(event.warehouseId(), event.totals(), event.actor());
    }

    @Scheduled(fixedDelay = 300_000, initialDelay = 300_000)
    public void recover() {
        publications.resubmitIncompletePublications(ResubmissionOptions.defaults()
                .withMinAge(Duration.ofMinutes(5))
                .withFilter(publication -> publication.getEvent() instanceof ReplenishmentRequestApprovedEvent
                        || publication.getEvent() instanceof TransferDispatchedEvent));
    }
}
