package com.minutemart.quickcommerce.fulfillment.internal.dto;

import com.minutemart.quickcommerce.fulfillment.internal.enums.PickStatus;
import java.util.UUID;

public record RemovalResponse(UUID taskId, PickStatus status) {}
