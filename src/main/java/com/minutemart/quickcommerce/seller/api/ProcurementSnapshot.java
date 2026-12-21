package com.minutemart.quickcommerce.seller.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

/** Immutable purchase inputs. Quantities are catalog packs and prices are per pack. */
@Builder
public record ProcurementSnapshot(Supplier supplier, Agreement agreement, List<Item> items,
        String currency, BigDecimal subtotal, Instant preparedAt) {

    public ProcurementSnapshot {
        items = List.copyOf(items);
    }

    @Builder
    public record Supplier(UUID sellerId, String sellerCode, String legalName, String gstNumber,
            Address registeredAddress) {}

    @Builder
    public record Address(String addressLine1, String addressLine2, String city, String state,
            String postalCode, String countryCode) {}

    @Builder
    public record Agreement(UUID agreementId, String agreementNumber, long version, int paymentCycleDays,
            String paymentDueBasis, String ownershipTransferPoint, LocalDate effectiveFrom, LocalDate effectiveUntil) {}

    @Builder
    public record Item(UUID listingId, long listingVersion, UUID skuId, String skuCode, String skuName,
            String sellerSkuCode, BigDecimal packQuantity, String unitOfMeasure, String storageType,
            BigDecimal packLengthCm, BigDecimal packWidthCm, BigDecimal packHeightCm,
            boolean perishable, int minimumOrderQuantity, int orderedQuantity, BigDecimal unitSupplyPrice,
            String currency, int leadTimeDays, BigDecimal lineAmount) {}
}
