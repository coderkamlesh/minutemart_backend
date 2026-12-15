package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.WarehouseZone;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record ZoneResponse(UUID id, UUID warehouseId, String code, ZoneDetails details,
        WarehouseStatus status, UUID createdBy, UUID updatedBy, Instant createdAt, Instant updatedAt, long version) {

    public static ZoneResponse from(WarehouseZone zone) {
        return ZoneResponse.builder()
                .id(zone.getId())
                .warehouseId(zone.getWarehouseId())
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
