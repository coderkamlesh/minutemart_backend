package com.minutemart.quickcommerce.delivery.internal.dto;

import com.minutemart.quickcommerce.order.api.OrderDeliveryApi.Destination;
import java.util.UUID;

public record PartnerTrip(UUID assignmentId, TripProgress progress, Destination destination, UUID returnStoreId) {}
