package com.minutemart.quickcommerce.fulfillment.internal.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.UUID;
import lombok.Builder;

@Builder
public record ScanRequest(@NotNull UUID operationId, @NotNull UUID allocationId, @NotNull UUID skuId,
                          @NotNull UUID batchId, @NotNull UUID binId, @Positive long quantity) {}
