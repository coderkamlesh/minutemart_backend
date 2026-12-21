package com.minutemart.quickcommerce.fulfillment.internal.dto;

import com.minutemart.quickcommerce.fulfillment.internal.enums.PackageCustody;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record PackageReceipt(UUID packageId, String packageCode, UUID orderId, long totalPacks,
                             PackageCustody custody, Instant packedAt) {}
