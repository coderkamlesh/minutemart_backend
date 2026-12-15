package com.minutemart.quickcommerce.store.internal.dto;

import com.minutemart.quickcommerce.store.internal.entity.StoreAssortment;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record AssortmentResponse(UUID id, UUID storeId, UUID skuId, boolean listed, StockLevels levels,
        UUID createdBy, UUID updatedBy, Instant createdAt, Instant updatedAt, long version) {
    public static AssortmentResponse from(StoreAssortment item) {
        return AssortmentResponse.builder()
                .id(item.getId())
                .storeId(item.getStoreId())
                .skuId(item.getSkuId())
                .listed(item.isListed())
                .levels(new StockLevels(item.getReorderLevel(), item.getMaximumStockLevel()))
                .createdBy(item.getCreatedBy())
                .updatedBy(item.getUpdatedBy())
                .createdAt(item.getCreatedAt())
                .updatedAt(item.getUpdatedAt())
                .version(item.getVersion())
                .build();
    }
}
