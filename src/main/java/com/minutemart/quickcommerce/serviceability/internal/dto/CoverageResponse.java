package com.minutemart.quickcommerce.serviceability.internal.dto;

import com.minutemart.quickcommerce.serviceability.internal.entity.StoreCoverage;
import com.minutemart.quickcommerce.serviceability.internal.enums.CoverageStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record CoverageResponse(
        UUID id,
        String countryCode,
        String postalCode,
        UUID storeId,
        int priority,
        CoverageStatus status,
        long coverageRevision,
        UUID createdBy,
        UUID updatedBy,
        Instant createdAt,
        Instant updatedAt,
        long version) {

    public static CoverageResponse from(StoreCoverage row, long coverageRevision) {
        return CoverageResponse.builder()
                .id(row.getId())
                .countryCode(row.getCountryCode())
                .postalCode(row.getPostalCode())
                .storeId(row.getStoreId())
                .priority(row.getPriority())
                .status(row.getStatus())
                .coverageRevision(coverageRevision)
                .createdBy(row.getCreatedBy())
                .updatedBy(row.getUpdatedBy())
                .createdAt(row.getCreatedAt())
                .updatedAt(row.getUpdatedAt())
                .version(row.getVersion())
                .build();
    }
}
