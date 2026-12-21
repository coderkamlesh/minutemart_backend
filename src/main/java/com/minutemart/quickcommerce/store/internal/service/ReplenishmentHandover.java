package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.store.events.ReplenishmentRequestApprovedEvent;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentDetails;
import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentStatus;
import java.util.ArrayList;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ReplenishmentHandover {
    private final ApplicationEventPublisher events;

    void publish(ReplenishmentDetails details) {
        var request = details.request();
        var status = request.status();
        if (status != ReplenishmentStatus.APPROVED && status != ReplenishmentStatus.PARTIALLY_APPROVED) {
            return;
        }
        var approved = new ArrayList<ReplenishmentRequestApprovedEvent.Line>();
        boolean shortfall = false;
        int expectedLine = 1;
        for (var line : details.lines()) {
            var quantity = line.approvedQuantity();
            if (line.lineNumber() != expectedLine++ || quantity == null || quantity < 0
                    || quantity > line.requestedQuantity()) {
                throw new IllegalStateException("Invalid replenishment decision: " + request.id());
            }
            shortfall |= quantity < line.requestedQuantity();
            if (quantity > 0) {
                approved.add(ReplenishmentRequestApprovedEvent.Line.builder()
                        .requestItemId(line.id())
                        .lineNumber(line.lineNumber())
                        .skuId(line.skuId())
                        .storageType(line.storageType().name())
                        .requestedQuantity(line.requestedQuantity())
                        .approvedQuantity(quantity)
                        .build());
            }
        }
        if (approved.isEmpty() || shortfall != (status == ReplenishmentStatus.PARTIALLY_APPROVED)
                || request.reviewedAt() == null || request.reviewedBy() == null) {
            throw new IllegalStateException("Inconsistent replenishment approval: " + request.id());
        }
        events.publishEvent(ReplenishmentRequestApprovedEvent.builder()
                .requestId(request.id())
                .requestNumber(request.requestNumber())
                .requestVersion(request.version())
                .warehouseId(request.warehouseId())
                .storeId(request.storeId())
                .priority(request.priority().name())
                .reviewedBy(request.reviewedBy())
                .reviewedAt(request.reviewedAt())
                .lines(approved)
                .build());
    }
}
