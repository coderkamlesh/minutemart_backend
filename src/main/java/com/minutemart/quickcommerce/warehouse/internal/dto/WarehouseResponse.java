package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.Warehouse;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record WarehouseResponse(UUID id, String code, WarehouseDetails details, WarehouseStatus status,
        UUID createdBy, UUID updatedBy, Instant createdAt, Instant updatedAt, long version) {

    public static WarehouseResponse from(Warehouse warehouse) {
        var details = WarehouseDetails.builder()
                .name(warehouse.getName())
                .address(warehouse.getAddress())
                .city(warehouse.getCity())
                .state(warehouse.getState())
                .postalCode(warehouse.getPostalCode())
                .latitude(warehouse.getLatitude())
                .longitude(warehouse.getLongitude())
                .storageCapacityM3(warehouse.getStorageCapacityM3())
                .build();
        return WarehouseResponse.builder()
                .id(warehouse.getId())
                .code(warehouse.getCode())
                .details(details)
                .status(warehouse.getStatus())
                .createdBy(warehouse.getCreatedBy())
                .updatedBy(warehouse.getUpdatedBy())
                .createdAt(warehouse.getCreatedAt())
                .updatedAt(warehouse.getUpdatedAt())
                .version(warehouse.getVersion())
                .build();
    }
}
