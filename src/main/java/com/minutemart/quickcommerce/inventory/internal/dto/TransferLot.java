package com.minutemart.quickcommerce.inventory.internal.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Builder;

@Builder
public record TransferLot(UUID stockId, UUID batchId, UUID binId, String batchNumber,
        LocalDate expiryDate, BigDecimal packVolumeM3) {}
