package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.dto.SellerChecklist;
import com.minutemart.quickcommerce.seller.internal.dto.SellerReviewDetails;
import com.minutemart.quickcommerce.seller.internal.dto.SellerReviewPage;
import com.minutemart.quickcommerce.seller.internal.dto.SellerStatusChange;
import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerType;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerStatusHistoryRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SellerReviewQuery {
    private final SellerRepository sellers;
    private final SellerStatusHistoryRepository history;
    private final SellerChecklistPolicy checklist;
    private final SellerAddressService addresses;

    public SellerReviewPage list(SellerStatus status, SellerType type, int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new SellerException(HttpStatus.BAD_REQUEST, SellerErrorCode.SELLER_PAGE_INVALID);
        }
        var result = sellers.reviewQueue(status, type, PageRequest.of(page, size));
        return new SellerReviewPage(result.getContent().stream().map(SellerReviewPage.Entry::from).toList(),
                page, size, result.getTotalElements());
    }

    public SellerReviewDetails details(UUID id) {
        var seller = seller(id);
        return SellerReviewDetails.from(seller, addresses.list(seller.getOwnerAccountId()));
    }

    public SellerChecklist ownerChecklist(UUID owner) {
        return checklist.evaluate(owned(owner), Instant.now());
    }

    public SellerChecklist checklist(UUID id) {
        return checklist.evaluate(seller(id), Instant.now());
    }

    public List<SellerStatusChange> ownerHistory(UUID owner) {
        return changes(owned(owner).getId(), false);
    }

    public List<SellerStatusChange> history(UUID id) {
        return changes(seller(id).getId(), true);
    }

    private List<SellerStatusChange> changes(UUID id, boolean showActor) {
        return history.findBySellerIdOrderBySellerVersionDesc(id).stream()
                .map(row -> SellerStatusChange.from(row, showActor)).toList();
    }

    private Seller owned(UUID owner) {
        return sellers.findByOwnerAccountId(owner).orElseThrow(SellerReviewQuery::missing);
    }

    private Seller seller(UUID id) {
        return sellers.findById(id).orElseThrow(SellerReviewQuery::missing);
    }

    private static SellerException missing() {
        return new SellerException(HttpStatus.NOT_FOUND, SellerErrorCode.SELLER_NOT_FOUND);
    }
}
