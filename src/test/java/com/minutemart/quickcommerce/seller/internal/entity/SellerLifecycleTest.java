package com.minutemart.quickcommerce.seller.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.seller.internal.dto.SellerBusinessDetails;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerType;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SellerLifecycleTest {
    private final UUID owner = UUID.randomUUID();
    private final UUID admin = UUID.randomUUID();
    private final Instant now = Instant.parse("2027-01-01T00:00:00Z");
    private final Seller seller = new Seller(owner, details("Supplier"), now);

    @Test
    void invalidOrSelfDirectedDecisionsNeverMoveTheApplication() {
        assertThatThrownBy(() -> seller.approve(admin, now)).isInstanceOf(SellerException.class);
        assertThatThrownBy(() -> seller.reopen(now)).isInstanceOf(SellerException.class);
        seller.submit(now);
        assertThatThrownBy(() -> seller.classify(owner, false, false, now)).isInstanceOf(SellerException.class);
        assertThatThrownBy(() -> seller.approve(admin, now)).isInstanceOf(SellerException.class);
        seller.classify(admin, false, false, now);
        assertThatThrownBy(() -> seller.approve(owner, now)).isInstanceOf(SellerException.class);
        assertThatThrownBy(() -> seller.reject(admin, " ", now)).isInstanceOf(SellerException.class);
        assertThat(seller.getStatus()).isEqualTo(SellerStatus.PENDING_VERIFICATION);
        seller.approve(admin, now);
        assertThatThrownBy(() -> seller.suspend(admin, null, now)).isInstanceOf(SellerException.class);
        assertThatThrownBy(() -> seller.reject(admin, "Late review", now)).isInstanceOf(SellerException.class);
        assertThat(seller.getStatus()).isEqualTo(SellerStatus.APPROVED);
    }

    @Test
    void businessIdentityChangesInvalidateThePreviousClassification() {
        seller.classify(admin, false, false, now);
        seller.submit(now);
        seller.reject(admin, "Correct legal name", now);
        seller.reopen(now);
        seller.revise(details("Corrected name"), seller.getVersion(), now);
        assertThat(seller.getRejectionReason()).isNull();
        assertThat(seller.getFoodSupplier()).isNull();
        assertThat(seller.getBusinessRegistrationRequired()).isNull();
    }

    private SellerBusinessDetails details(String name) {
        return SellerBusinessDetails.builder().legalName(name).displayName("Supplier")
                .sellerType(SellerType.DISTRIBUTOR).build();
    }
}
