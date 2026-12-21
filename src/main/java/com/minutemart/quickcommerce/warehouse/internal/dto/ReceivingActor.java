package com.minutemart.quickcommerce.warehouse.internal.dto;

import java.util.Set;
import java.util.UUID;

public record ReceivingActor(UUID accountId, Set<String> roles) {
    public ReceivingActor {
        roles = Set.copyOf(roles);
    }
}
