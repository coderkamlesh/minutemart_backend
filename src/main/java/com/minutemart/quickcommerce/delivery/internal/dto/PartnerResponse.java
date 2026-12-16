package com.minutemart.quickcommerce.delivery.internal.dto;

import com.minutemart.quickcommerce.delivery.internal.entity.DeliveryPartner;
import com.minutemart.quickcommerce.delivery.internal.enums.PartnerStatus;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record PartnerResponse(UUID id, UUID storeId, UUID accountId, PartnerStatus status,
        UUID changedBy, Instant changedAt, long version) {
    public static PartnerResponse from(DeliveryPartner partner) {
        return PartnerResponse.builder()
                .id(partner.getId())
                .storeId(partner.getStoreId())
                .accountId(partner.getAccountId())
                .status(partner.getStatus())
                .changedBy(partner.getChangedBy())
                .changedAt(partner.getChangedAt())
                .version(partner.getVersion())
                .build();
    }
}
