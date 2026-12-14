package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.api.SellerTradingApi;
import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerRepository;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class SellerTradingService implements SellerTradingApi {
    private final SellerRepository sellers;
    private final SellerEligibility eligibility;

    /** Seller-initiated operations must use the authenticated owner, never a client-supplied seller ID. */
    public UUID requireTradingOwner(Jwt jwt) {
        UUID owner = AuthenticatedAccount.accountId(jwt);
        var roles = jwt.getClaimAsStringList("roles");
        if (roles == null || !roles.contains("SELLER")) { throw denied(); }
        var seller = sellers.findByOwnerForUpdate(owner).orElseThrow(SellerTradingService::denied);
        requireEligible(seller);
        return seller.getId();
    }

    @Override
    public void requireEligible(UUID sellerId) {
        requireEligible(sellers.findByIdForUpdate(sellerId).orElseThrow(SellerTradingService::denied));
    }

    private void requireEligible(Seller seller) {
        if (seller.getStatus() != SellerStatus.APPROVED) { throw denied(); }
        eligibility.requireCurrent(seller);
    }

    private static SellerException denied() {
        return new SellerException(HttpStatus.FORBIDDEN, SellerErrorCode.SELLER_TRADING_DISABLED);
    }
}
