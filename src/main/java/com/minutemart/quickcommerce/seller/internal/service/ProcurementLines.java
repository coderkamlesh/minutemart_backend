package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.catalog.api.CatalogSkuApi;
import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.seller.api.PreparePurchaseCommand;
import com.minutemart.quickcommerce.seller.api.ProcurementSnapshot;
import com.minutemart.quickcommerce.seller.internal.entity.SellerListing;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerListingRepository;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ProcurementLines {
    private final SellerListingRepository listings;
    private final CatalogSkuApi catalog;

    List<ProcurementSnapshot.Item> prepare(PreparePurchaseCommand command) {
        var lines = command.lines();
        if (lines.isEmpty() || lines.size() > 500) { throw invalid(); }
        var ids = new HashSet<UUID>();
        var skus = new HashSet<UUID>();
        for (var line : lines) {
            if (line.listingId() == null || line.skuId() == null || !ids.add(line.listingId())
                    || !skus.add(line.skuId()) || line.orderedQuantity() <= 0 || line.listingVersion() < 0
                    || line.expectedUnitPrice() == null || line.expectedUnitPrice().signum() <= 0) {
                throw invalid();
            }
        }
        var offers = listings.findBySellerIdAndIdIn(command.sellerId(), ids).stream()
                .collect(Collectors.toMap(SellerListing::getId, Function.identity()));
        if (offers.size() != ids.size()) { throw ListingAccess.missing(); }
        for (var line : lines) {
            var listing = offers.get(line.listingId());
            if (!listing.getSkuId().equals(line.skuId())) { throw invalid(); }
            listing.requirePurchasable(line.listingVersion(), line.expectedUnitPrice(), line.orderedQuantity());
        }
        var catalogItems = catalog.findSkusByIds(skus);
        return lines.stream().map(line -> item(offers.get(line.listingId()),
                catalogItems.get(line.skuId()), line.orderedQuantity())).toList();
    }

    private static ProcurementSnapshot.Item item(SellerListing listing, SkuSnapshot sku, int quantity) {
        if (sku == null || sku.status() != SkuStatus.ACTIVE || !listing.getSkuId().equals(sku.id())) {
            throw ListingAccess.inactiveSku();
        }
        BigDecimal unitPrice = listing.getApprovedSupplyPrice();
        return ProcurementSnapshot.Item.builder()
                .listingId(listing.getId()).listingVersion(listing.getVersion())
                .skuId(sku.id()).skuCode(sku.skuCode()).skuName(sku.name())
                .sellerSkuCode(listing.getSellerSkuCode()).packQuantity(sku.packQuantity())
                .packLengthCm(sku.packLengthCm())
                .packWidthCm(sku.packWidthCm())
                .packHeightCm(sku.packHeightCm())
                .unitOfMeasure(sku.unitOfMeasure().name()).storageType(sku.storageType().name())
                .perishable(sku.perishable()).minimumOrderQuantity(listing.getMinimumOrderQuantity())
                .orderedQuantity(quantity).unitSupplyPrice(unitPrice).currency(listing.getCurrency())
                .leadTimeDays(listing.getLeadTimeDays()).lineAmount(unitPrice.multiply(BigDecimal.valueOf(quantity)))
                .build();
    }

    private static SellerException invalid() {
        return new SellerException(HttpStatus.BAD_REQUEST, SellerErrorCode.PURCHASE_INVALID);
    }
}
