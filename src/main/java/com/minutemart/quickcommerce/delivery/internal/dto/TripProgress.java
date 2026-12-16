package com.minutemart.quickcommerce.delivery.internal.dto;

import com.minutemart.quickcommerce.delivery.internal.enums.TripStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record TripProgress(UUID orderId, TripStatus status, Instant pickedUpAt,
        Instant startedAt, Instant deliveredAt, int attemptNumber) {}
