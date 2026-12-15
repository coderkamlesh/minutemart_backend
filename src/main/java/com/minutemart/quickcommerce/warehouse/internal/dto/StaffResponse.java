package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.entity.WarehouseStaff;
import com.minutemart.quickcommerce.warehouse.internal.enums.StaffDesignation;
import com.minutemart.quickcommerce.warehouse.internal.enums.StaffStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record StaffResponse(UUID id, UUID warehouseId, UUID accountId, StaffDesignation designation,
        StaffStatus status, UUID createdBy, UUID updatedBy, Instant createdAt, Instant updatedAt, long version) {

    public static StaffResponse from(WarehouseStaff staff) {
        return StaffResponse.builder()
                .id(staff.getId())
                .warehouseId(staff.getWarehouseId())
                .accountId(staff.getAccountId())
                .designation(staff.getDesignation())
                .status(staff.getStatus())
                .createdBy(staff.getCreatedBy())
                .updatedBy(staff.getUpdatedBy())
                .createdAt(staff.getCreatedAt())
                .updatedAt(staff.getUpdatedAt())
                .version(staff.getVersion())
                .build();
    }
}
