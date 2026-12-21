package com.minutemart.quickcommerce.store.internal.dto;

import com.minutemart.quickcommerce.store.internal.entity.StoreBin;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record BinResponse(UUID id, UUID zoneId, String binCode, BinDetails details,
        BigDecimal occupiedVolumeM3, DarkStoreStatus status, UUID createdBy, UUID updatedBy, Instant createdAt, Instant updatedAt, long version) {

    public static BinResponse from(StoreBin bin) {
        return BinResponse.builder()
                .id(bin.getId())
                .zoneId(bin.getZoneId())
                .binCode(bin.getBinCode())
                .details(new BinDetails(bin.getCapacityM3()))
                .occupiedVolumeM3(bin.getOccupiedVolumeM3())
                .status(bin.getStatus())
                .createdBy(bin.getCreatedBy())
                .updatedBy(bin.getUpdatedBy())
                .createdAt(bin.getCreatedAt())
                .updatedAt(bin.getUpdatedAt())
                .version(bin.getVersion())
                .build();
    }
}
