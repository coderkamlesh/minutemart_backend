package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.dto.SellerBusinessDetails;
import com.minutemart.quickcommerce.seller.internal.dto.SellerRegistrationResponse;
import com.minutemart.quickcommerce.seller.internal.dto.UpdateSellerDraftRequest;
import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class SellerRegistrationService {
    private final SellerRepository sellers;
    private final TransactionTemplate transactions;

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public SellerRegistrationResponse register(UUID owner, SellerBusinessDetails business) {
        try {
            return transactions.execute(status -> sellers.findByOwnerAccountId(owner)
                    .map(SellerRegistrationResponse::from)
                    .orElseGet(() -> SellerRegistrationResponse.from(
                            sellers.saveAndFlush(new Seller(owner, business, Instant.now())))));
        } catch (DataIntegrityViolationException conflict) {
            // The losing insert must roll back before we can read the winning draft.
            return sellers.findByOwnerAccountId(owner)
                    .map(SellerRegistrationResponse::from)
                    .orElseThrow(() -> conflict);
        }
    }

    @Transactional(readOnly = true)
    public SellerRegistrationResponse current(UUID owner) {
        return sellers.findByOwnerAccountId(owner)
                .map(SellerRegistrationResponse::from)
                .orElseThrow(SellerRegistrationService::notFound);
    }

    @Transactional
    public SellerRegistrationResponse update(UUID owner, UpdateSellerDraftRequest request) {
        Seller seller = sellers.findByOwnerForUpdate(owner).orElseThrow(SellerRegistrationService::notFound);
        seller.revise(request.business(), request.version(), Instant.now());
        sellers.flush();
        return SellerRegistrationResponse.from(seller);
    }

    private static SellerException notFound() {
        return new SellerException(HttpStatus.NOT_FOUND, SellerErrorCode.SELLER_NOT_FOUND);
    }
}
