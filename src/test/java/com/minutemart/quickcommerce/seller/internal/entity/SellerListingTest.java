package com.minutemart.quickcommerce.seller.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.seller.internal.dto.ListingTerms;
import com.minutemart.quickcommerce.seller.internal.enums.ListingAction;
import com.minutemart.quickcommerce.seller.internal.enums.ListingActor;
import com.minutemart.quickcommerce.seller.internal.enums.ListingStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SellerListingTest {
    private final UUID admin = UUID.randomUUID();
    private final Instant now = Instant.now();
    private final BigDecimal price = new BigDecimal("42.50");
    private final ListingTerms terms = new ListingTerms("PACK-1", price, 10, 2);
    private final SellerListing listing = new SellerListing(UUID.randomUUID(), UUID.randomUUID(),
            terms, UUID.randomUUID(), ListingActor.SELLER, now);

    @Test
    void rejectionAllowsCorrectionButOnlySubmittedOffersCanBeApproved() {
        assertThatThrownBy(() -> listing.approve(admin, price, now)).isInstanceOf(SellerException.class);
        listing.submit(now);
        assertThatThrownBy(() -> listing.reject(" ", now)).isInstanceOf(SellerException.class);
        listing.reject("Incorrect pack size", now);
        assertThat(listing.getStatus()).isEqualTo(ListingStatus.REJECTED);
        listing.edit(new ListingTerms("PACK-2", price, 20, 3), now);
        assertThat(listing.getRejectionReason()).isNull();
        assertThat(listing.getStatus()).isEqualTo(ListingStatus.DRAFT);
        listing.submit(now);
        listing.approve(admin, price, now);
        assertThatThrownBy(() -> listing.edit(terms, now)).isInstanceOf(SellerException.class);
    }

    @Test
    void oldPriceRemainsUsableUntilAnExplicitRevisionApproval() {
        listing.submit(now);
        listing.approve(admin, price, now);
        listing.proposePrice(new BigDecimal("46.00"), now);
        listing.requirePurchasable(0, price, 10);
        assertThatThrownBy(() -> listing.proposePrice(BigDecimal.TEN, now)).isInstanceOf(SellerException.class);
        assertThat(listing.reject("Too high", now)).isEqualTo(ListingAction.PRICE_REJECTED);
        assertThat(listing.getStatus()).isEqualTo(ListingStatus.ACTIVE);
        listing.requirePurchasable(0, price, 10);
        listing.proposePrice(new BigDecimal("45.00"), now);
        assertThat(listing.approve(admin, new BigDecimal("44.00"), now)).isEqualTo(ListingAction.PRICE_APPROVED);
        assertThatThrownBy(() -> listing.requirePurchasable(0, price, 10)).isInstanceOfSatisfying(SellerException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.PURCHASE_PRICE_CHANGED));
    }

    @Test
    void deactivationCancelsPendingRevisionAndReactivationKeepsLastApprovedPrice() {
        listing.submit(now);
        listing.approve(admin, price, now);
        listing.proposePrice(BigDecimal.TEN, now);
        listing.deactivate("Unavailable", now);
        assertThatThrownBy(() -> listing.requirePurchasable(0, price, 10)).isInstanceOf(SellerException.class);
        listing.reactivate(now);
        assertThat(listing.isPriceRevisionPending()).isFalse();
        assertThatThrownBy(() -> listing.approve(admin, BigDecimal.TEN, now)).isInstanceOf(SellerException.class);
        listing.requirePurchasable(0, price, 10);
        assertThatThrownBy(() -> listing.requirePurchasable(0, price, 9)).isInstanceOfSatisfying(SellerException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.PURCHASE_BELOW_MINIMUM));
    }

    @Test
    void pricesAreNeverSilentlyRoundedAndQuantitiesMustBePositive() {
        assertThatThrownBy(() -> listing.edit(new ListingTerms("A", new BigDecimal("0.001"), 1, 0), now))
                .isInstanceOf(SellerException.class);
        assertThatThrownBy(() -> listing.edit(new ListingTerms("A", price, 0, 0), now))
                .isInstanceOf(SellerException.class);
    }
}
