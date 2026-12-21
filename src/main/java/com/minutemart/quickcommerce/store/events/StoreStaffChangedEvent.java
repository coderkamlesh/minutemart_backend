package com.minutemart.quickcommerce.store.events;

import java.util.UUID;

public record StoreStaffChangedEvent(UUID staffId, UUID accountId, long version) {}
