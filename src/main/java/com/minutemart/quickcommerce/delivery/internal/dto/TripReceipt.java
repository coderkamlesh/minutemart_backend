package com.minutemart.quickcommerce.delivery.internal.dto;

import com.minutemart.quickcommerce.delivery.internal.enums.TripFailureReason;
import com.minutemart.quickcommerce.delivery.internal.enums.TripStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record TripReceipt(UUID operationId, UUID assignmentId, TripStatus status, Instant occurredAt,
        int attemptNumber, TripFailureReason reason) {}
