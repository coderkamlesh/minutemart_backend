package com.minutemart.quickcommerce.seller.internal.dto;

import java.math.BigDecimal;
import java.util.UUID;
import lombok.Builder;

@Builder
public record SupplierOffer(UUID sellerId, String sellerCode, String legalName, UUID listingId, long listingVersion,
        UUID skuId, String sellerSkuCode, BigDecimal approvedSupplyPrice, String currency, int minimumOrderQuantity,
        int leadTimeDays, boolean tradingEligible) {}
