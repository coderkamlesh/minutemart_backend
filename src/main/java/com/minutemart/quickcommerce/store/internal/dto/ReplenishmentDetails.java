package com.minutemart.quickcommerce.store.internal.dto;

import com.minutemart.quickcommerce.store.internal.entity.ReplenishmentRequest;
import com.minutemart.quickcommerce.store.internal.entity.ReplenishmentRequestItem;
import java.util.List;

public record ReplenishmentDetails(ReplenishmentSummary request, List<ReplenishmentLine> lines) {
    public static ReplenishmentDetails from(ReplenishmentRequest request, List<ReplenishmentRequestItem> items) {
        return new ReplenishmentDetails(ReplenishmentSummary.from(request),
                items.stream().map(ReplenishmentLine::from).toList());
    }
}
