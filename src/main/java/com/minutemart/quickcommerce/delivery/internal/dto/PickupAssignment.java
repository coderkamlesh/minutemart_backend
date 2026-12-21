package com.minutemart.quickcommerce.delivery.internal.dto;

import java.util.UUID;

public record PickupAssignment(UUID assignmentId, UUID packageId, UUID storeId, long totalPacks) {}
