package com.minutemart.quickcommerce.warehouse.internal.dto;

import java.math.BigDecimal;
import java.util.UUID;
import lombok.Builder;

@Builder
public record EligibleBin(UUID binId, String binCode, UUID zoneId, BigDecimal availableVolumeM3,
        BigDecimal packVolumeM3, int allocatableQuantity) {
}
