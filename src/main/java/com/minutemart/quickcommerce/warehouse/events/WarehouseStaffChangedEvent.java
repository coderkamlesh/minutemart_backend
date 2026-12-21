package com.minutemart.quickcommerce.warehouse.events;

import java.util.UUID;

public record WarehouseStaffChangedEvent(UUID staffId, UUID accountId, long version) {}
