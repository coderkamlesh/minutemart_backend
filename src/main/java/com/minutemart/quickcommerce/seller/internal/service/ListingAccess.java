package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.catalog.api.CatalogSkuApi;
import com.minutemart.quickcommerce.seller.internal.entity.SellerListing;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerListingRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerRepository;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ListingAccess {
    private final SellerRepository sellers;
    private final SellerListingRepository listings;
    private final SellerTradingService trading;
    private final CatalogSkuApi catalog;

    UUID owner(Jwt jwt) {
        return sellers.findByOwnerAccountId(AuthenticatedAccount.accountId(jwt))
                .orElseThrow(ListingAccess::missingSeller).getId();
    }

    void requireSeller(UUID sellerId) {
        if (!sellers.existsById(sellerId)) { throw missingSeller(); }
    }

    void lockAdmin(UUID sellerId, UUID admin, boolean requireTrading) {
        var seller = sellers.findByIdForUpdate(sellerId).orElseThrow(ListingAccess::missingSeller);
        seller.requireAdmin(admin);
        if (requireTrading) { trading.requireEligible(sellerId); }
    }

    SellerListing get(UUID sellerId, UUID id) {
        return listings.findBySellerIdAndId(sellerId, id).orElseThrow(ListingAccess::missing);
    }

    SellerListing current(UUID sellerId, UUID id, long version, boolean requireActiveSku) {
        var listing = get(sellerId, id);
        listing.requireVersion(version);
        if (requireActiveSku) { requireActiveSku(listing.getSkuId()); }
        return listing;
    }

    void requireActiveSku(UUID skuId) {
        if (!catalog.existsActiveSku(skuId)) { throw inactiveSku(); }
    }

    static SellerException missing() {
        return new SellerException(HttpStatus.NOT_FOUND, SellerErrorCode.LISTING_NOT_FOUND);
    }

    static SellerException inactiveSku() {
        return new SellerException(HttpStatus.CONFLICT, SellerErrorCode.LISTING_INACTIVE_SKU);
    }

    private static SellerException missingSeller() {
        return new SellerException(HttpStatus.NOT_FOUND, SellerErrorCode.SELLER_NOT_FOUND);
    }
}
