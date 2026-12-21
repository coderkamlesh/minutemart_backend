package com.minutemart.quickcommerce.fulfillment.internal.dto;

import java.util.UUID;
import lombok.Builder;

@Builder
public record PackageLine(UUID allocationId, UUID skuId, UUID batchId, UUID binId, long quantity) {}
