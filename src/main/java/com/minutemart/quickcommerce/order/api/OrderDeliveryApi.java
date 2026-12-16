package com.minutemart.quickcommerce.order.api;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import lombok.Builder;

public interface OrderDeliveryApi {
    boolean owns(UUID accountId, UUID orderId);

    /** Only for a verified in-transit assignment at this store. */
    Optional<Destination> destination(UUID orderId, UUID storeId);

    @Builder
    record Destination(String addressLine1, String addressLine2, String landmark, String city,
            String state, String postalCode, String countryCode, BigDecimal latitude, BigDecimal longitude,
            String deliveryInstructions) {}
}
