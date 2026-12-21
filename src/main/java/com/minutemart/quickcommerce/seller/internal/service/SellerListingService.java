package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.dto.CreateListingRequest;
import com.minutemart.quickcommerce.seller.internal.dto.ListingResponse;
import com.minutemart.quickcommerce.seller.internal.dto.ListingTerms;
import com.minutemart.quickcommerce.seller.internal.entity.SellerListing;
import com.minutemart.quickcommerce.seller.internal.entity.SellerListingHistory;
import com.minutemart.quickcommerce.seller.internal.enums.ListingAction;
import com.minutemart.quickcommerce.seller.internal.enums.ListingActor;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerListingHistoryRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerListingRepository;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class SellerListingService {
    private final ListingAccess access;
    private final SellerTradingService trading;
    private final SellerListingRepository listings;
    private final SellerListingHistoryRepository history;

    public ListingResponse create(Jwt jwt, CreateListingRequest request) {
        return create(trading.requireTradingOwner(jwt), request, AuthenticatedAccount.accountId(jwt), ListingActor.SELLER);
    }

    public ListingResponse createForSeller(UUID sellerId, UUID admin, CreateListingRequest request) {
        access.lockAdmin(sellerId, admin, true);
        return create(sellerId, request, admin, ListingActor.ADMIN);
    }

    private ListingResponse create(UUID sellerId, CreateListingRequest request, UUID actor, ListingActor type) {
        access.requireActiveSku(request.skuId());
        if (listings.existsBySellerIdAndSkuId(sellerId, request.skuId())) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.LISTING_EXISTS);
        }
        var listing = new SellerListing(sellerId, request.skuId(), request.terms(), actor, type, Instant.now());
        return save(listing, ListingAction.CREATED, actor, type);
    }

    public ListingResponse edit(Jwt jwt, UUID id, long version, ListingTerms terms) {
        var listing = access.current(trading.requireTradingOwner(jwt), id, version, true);
        return sellerChange(listing, listing.edit(terms, Instant.now()), jwt);
    }

    public ListingResponse submit(Jwt jwt, UUID id, long version) {
        var listing = access.current(trading.requireTradingOwner(jwt), id, version, true);
        return sellerChange(listing, listing.submit(Instant.now()), jwt);
    }

    public ListingResponse revisePrice(Jwt jwt, UUID id, long version, BigDecimal price) {
        var listing = access.current(trading.requireTradingOwner(jwt), id, version, true);
        return sellerChange(listing, listing.proposePrice(price, Instant.now()), jwt);
    }

    public ListingResponse deactivate(Jwt jwt, UUID id, long version, String reason) {
        var listing = access.current(trading.requireTradingOwner(jwt), id, version, false);
        return sellerChange(listing, listing.deactivate(reason, Instant.now()), jwt);
    }

    public ListingResponse approve(UUID sellerId, UUID admin, UUID id, long version, BigDecimal price) {
        access.lockAdmin(sellerId, admin, true);
        var listing = access.current(sellerId, id, version, true);
        return save(listing, listing.approve(admin, price, Instant.now()), admin, ListingActor.ADMIN);
    }

    public ListingResponse reject(UUID sellerId, UUID admin, UUID id, long version, String reason) {
        access.lockAdmin(sellerId, admin, false);
        var listing = access.current(sellerId, id, version, false);
        return save(listing, listing.reject(reason, Instant.now()), admin, ListingActor.ADMIN);
    }

    public ListingResponse deactivateForSeller(UUID sellerId, UUID admin, UUID id, long version, String reason) {
        access.lockAdmin(sellerId, admin, false);
        var listing = access.current(sellerId, id, version, false);
        return save(listing, listing.deactivate(reason, Instant.now()), admin, ListingActor.ADMIN);
    }

    public ListingResponse reactivate(UUID sellerId, UUID admin, UUID id, long version) {
        access.lockAdmin(sellerId, admin, true);
        var listing = access.current(sellerId, id, version, true);
        return save(listing, listing.reactivate(Instant.now()), admin, ListingActor.ADMIN);
    }

    private ListingResponse sellerChange(SellerListing listing, ListingAction action, Jwt jwt) {
        return save(listing, action, AuthenticatedAccount.accountId(jwt), ListingActor.SELLER);
    }

    private ListingResponse save(SellerListing listing, ListingAction action, UUID actor, ListingActor type) {
        var saved = listings.saveAndFlush(listing);
        history.save(new SellerListingHistory(saved, action, actor, type));
        return ListingResponse.from(saved);
    }
}
