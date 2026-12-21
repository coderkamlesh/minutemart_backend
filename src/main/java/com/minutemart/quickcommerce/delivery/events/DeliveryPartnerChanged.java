package com.minutemart.quickcommerce.delivery.events;

import java.util.UUID;

public record DeliveryPartnerChanged(UUID partnerId, UUID accountId, long version) {}
