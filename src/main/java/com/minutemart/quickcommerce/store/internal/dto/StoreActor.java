package com.minutemart.quickcommerce.store.internal.dto;

import java.util.Set;
import java.util.UUID;

public record StoreActor(UUID accountId, Set<String> roles) {
    public StoreActor {
        roles = Set.copyOf(roles);
    }
}
