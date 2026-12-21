package com.minutemart.quickcommerce.store.internal.dto;

import com.minutemart.quickcommerce.store.internal.entity.StoreZone;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record ZoneResponse(UUID id, UUID storeId, String code, ZoneDetails details,
        DarkStoreStatus status, UUID createdBy, UUID updatedBy, Instant createdAt, Instant updatedAt, long version) {

    public static ZoneResponse from(StoreZone zone) {
        return ZoneResponse.builder()
                .id(zone.getId())
                .storeId(zone.getStoreId())
                .code(zone.getCode())
                .details(new ZoneDetails(zone.getName(), zone.getStorageType()))
                .status(zone.getStatus())
                .createdBy(zone.getCreatedBy())
                .updatedBy(zone.getUpdatedBy())
                .createdAt(zone.getCreatedAt())
                .updatedAt(zone.getUpdatedAt())
                .version(zone.getVersion())
                .build();
    }
}
