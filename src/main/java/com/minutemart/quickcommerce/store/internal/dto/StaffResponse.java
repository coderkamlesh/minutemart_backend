package com.minutemart.quickcommerce.store.internal.dto;

import com.minutemart.quickcommerce.store.internal.entity.StoreStaff;
import com.minutemart.quickcommerce.store.internal.enums.StaffDesignation;
import com.minutemart.quickcommerce.store.internal.enums.StaffStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record StaffResponse(UUID id, UUID storeId, UUID accountId, StaffDesignation designation,
        StaffStatus status, UUID createdBy, UUID updatedBy, Instant createdAt, Instant updatedAt, long version) {

    public static StaffResponse from(StoreStaff staff) {
        return StaffResponse.builder()
                .id(staff.getId())
                .storeId(staff.getStoreId())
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
