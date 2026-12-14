package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.dto.ListingChange;
import com.minutemart.quickcommerce.seller.internal.dto.ListingPage;
import com.minutemart.quickcommerce.seller.internal.dto.ListingResponse;
import com.minutemart.quickcommerce.seller.internal.enums.ListingStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerListingHistoryRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerListingRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SellerListingQuery {
    private final ListingAccess access;
    private final SellerListingRepository listings;
    private final SellerListingHistoryRepository history;

    public ListingPage<ListingResponse> mine(Jwt jwt, ListingStatus status, int page, int size) {
        return list(access.owner(jwt), status, page, size);
    }

    public ListingPage<ListingResponse> list(UUID sellerId, ListingStatus status, int page, int size) {
        access.requireSeller(sellerId);
        var rows = listings.listings(sellerId, status, page(page, size));
        return new ListingPage<>(rows.getContent().stream().map(ListingResponse::from).toList(),
                page, size, rows.getTotalElements());
    }

    public ListingResponse mine(Jwt jwt, UUID id) {
        return get(access.owner(jwt), id);
    }

    public ListingResponse get(UUID sellerId, UUID id) {
        return ListingResponse.from(access.get(sellerId, id));
    }

    public ListingPage<ListingChange> ownerHistory(Jwt jwt, UUID id, int page, int size) {
        return changes(access.owner(jwt), id, page, size, false);
    }

    public ListingPage<ListingChange> history(UUID sellerId, UUID id, int page, int size) {
        return changes(sellerId, id, page, size, true);
    }

    private ListingPage<ListingChange> changes(UUID sellerId, UUID id, int page, int size, boolean showActor) {
        access.get(sellerId, id);
        var rows = history.findByListingIdOrderByListingVersionDesc(id, page(page, size));
        return new ListingPage<>(rows.getContent().stream().map(row -> ListingChange.from(row, showActor)).toList(),
                page, size, rows.getTotalElements());
    }

    static PageRequest page(int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new SellerException(HttpStatus.BAD_REQUEST, SellerErrorCode.SELLER_PAGE_INVALID);
        }
        return PageRequest.of(page, size);
    }
}
