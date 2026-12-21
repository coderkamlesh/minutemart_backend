package com.minutemart.quickcommerce.inventory.internal.dto;

import java.util.Set;
import java.util.UUID;

public record TransferActor(UUID accountId, Set<String> roles) {
    public TransferActor {
        roles = Set.copyOf(roles);
    }
}
