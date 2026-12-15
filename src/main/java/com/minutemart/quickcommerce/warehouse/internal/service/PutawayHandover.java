package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.entity.Putaway;
import com.minutemart.quickcommerce.warehouse.internal.enums.PutawayStatus;
import com.minutemart.quickcommerce.warehouse.internal.repository.PutawayQueries;
import com.minutemart.quickcommerce.warehouse.internal.repository.PutawayRepository;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PutawayHandover {
    private final PutawayRepository putaways;
    private final PutawayQueries putawayQueries;
    private final ApplicationEventPublisher events;

    @Transactional
    public void reconcile(UUID id) {
        putaways.lockUnpublished(id).ifPresent(putaway -> publish(putaway, putawayQueries.itemCount(id)));
    }

    @Transactional
    public void publish(Putaway putaway, long expectedItems) {
        if (putaway.getStatus() != PutawayStatus.COMPLETED || putaway.getHandoverPublishedAt() != null) {
            return;
        }
        // Live and historical deliveries use the same persisted snapshots.
        var facts = putawayQueries.handoverEvents(putaway.getId());
        if (facts.isEmpty() || facts.size() != expectedItems) {
            throw new IllegalStateException("Incomplete putaway handover: " + putaway.getId());
        }
        facts.forEach(events::publishEvent);
        putaway.markHandoverPublished();
    }
}
