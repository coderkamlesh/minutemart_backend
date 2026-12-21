package com.minutemart.quickcommerce.store.internal.dto;

import com.minutemart.quickcommerce.store.internal.entity.DarkStore;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record DarkStoreResponse(UUID id, String code, DarkStoreDetails details, DarkStoreStatus status,
        String timezone, boolean acceptingOrders, UUID createdBy, UUID updatedBy, Instant createdAt, Instant updatedAt, long version) {

    public static DarkStoreResponse from(DarkStore store) {
        var details = DarkStoreDetails.builder()
                .replenishmentWarehouseId(store.getReplenishmentWarehouseId())
                .name(store.getName())
                .address(store.getAddress())
                .city(store.getCity())
                .state(store.getState())
                .postalCode(store.getPostalCode())
                .latitude(store.getLatitude())
                .longitude(store.getLongitude())
                .storageCapacityM3(store.getStorageCapacityM3())
                .build();
        return DarkStoreResponse.builder()
                .id(store.getId())
                .code(store.getCode())
                .details(details)
                .status(store.getStatus())
                .timezone(store.getTimezone())
                .acceptingOrders(store.isAcceptingOrders())
                .createdBy(store.getCreatedBy())
                .updatedBy(store.getUpdatedBy())
                .createdAt(store.getCreatedAt())
                .updatedAt(store.getUpdatedAt())
                .version(store.getVersion())
                .build();
    }
}
