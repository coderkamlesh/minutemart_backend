package com.minutemart.quickcommerce.delivery.internal.dto;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record AssignmentReceipt(UUID assignmentId, UUID packageId, UUID partnerId,
        UUID operationId, UUID assignedBy, Instant assignedAt, long version) {}
