package com.minutemart.quickcommerce.seller.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.seller.internal.dto.SellerAddressDetails;
import com.minutemart.quickcommerce.seller.internal.dto.SellerBusinessDetails;
import com.minutemart.quickcommerce.seller.internal.enums.SellerAddressType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerType;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class SellerAddressTest {
    private final UUID sellerId = UUID.randomUUID();
    private final Instant now = Instant.now();

    @Test
    void singletonAddressesCannotHaveASecondLocationOrLoseTheirDefault() {
        for (var type : new SellerAddressType[] {SellerAddressType.REGISTERED, SellerAddressType.BILLING}) {
            var address = new SellerAddress(sellerId, details(type), true, now);
            assertThatThrownBy(() -> new SellerAddress(sellerId, details(type), false, now))
                    .isInstanceOfSatisfying(SellerException.class,
                            ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.SELLER_ADDRESS_ALREADY_EXISTS));
            assertThatThrownBy(() -> address.clearDefault(now)).isInstanceOf(IllegalStateException.class);
            assertThat(address.isDefaultAddress()).isTrue();
        }
    }

    @Test
    void editsCannotMoveTheDefaultToAnotherAddressType() {
        var address = new SellerAddress(sellerId, details(SellerAddressType.PICKUP), true, now);
        assertThatThrownBy(() -> address.revise(details(SellerAddressType.RETURN), address.getVersion(), now))
                .isInstanceOfSatisfying(SellerException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.SELLER_ADDRESS_TYPE_IMMUTABLE));
        assertThat(address.getAddressType()).isEqualTo(SellerAddressType.PICKUP);
    }

    @Test
    void onlyDraftSellersCanChangeTheirAddresses() {
        var business = SellerBusinessDetails.builder().legalName("Test Company").displayName("Test")
                .sellerType(SellerType.FARMER).build();
        var seller = new Seller(UUID.randomUUID(), business, now);
        for (SellerStatus status : SellerStatus.values()) {
            if (status == SellerStatus.DRAFT) {
                continue;
            }
            ReflectionTestUtils.setField(seller, "status", status);
            assertThatThrownBy(seller::requireDraft).isInstanceOfSatisfying(SellerException.class,
                    ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.SELLER_NOT_EDITABLE));
        }
    }

    private SellerAddressDetails details(SellerAddressType type) {
        return new SellerAddressDetails(type, "Plot 1", null, "Nashik", "Maharashtra", "422001", "IN");
    }
}
