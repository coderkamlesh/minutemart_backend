package com.minutemart.quickcommerce.seller.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.seller.internal.dto.SellerBusinessDetails;
import com.minutemart.quickcommerce.seller.internal.dto.SellerDocumentResponse;
import com.minutemart.quickcommerce.seller.internal.dto.SellerDocumentUpload;
import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import com.minutemart.quickcommerce.seller.internal.entity.SellerDocument;
import com.minutemart.quickcommerce.seller.internal.enums.SellerDocumentType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerType;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SellerDocumentPolicyTest {
    private final Instant now = Instant.parse("2026-01-01T00:00:00Z");
    private final UUID sellerId = UUID.randomUUID();

    @Test
    void expiryInvalidatesPreviousVerificationAndMaskingDoesNotLeakShortIds() {
        var document = verified(SellerDocumentType.FSSAI_LICENSE, "12345678901234", now.plusSeconds(60));
        assertThat(SellerDocumentResponse.from(document).documentNumber()).isEqualTo("****1234");
        assertThat(document.verifiedAt(now.plusSeconds(59))).isTrue();
        assertThat(document.verifiedAt(now.plusSeconds(60))).isFalse();
        assertThat(SellerDocumentResponse.from(verified(SellerDocumentType.ADDRESS_PROOF, "1234", null))
                .documentNumber()).isEqualTo("****");
    }

    @Test
    void foodAndBusinessDocumentsAreRequiredOnlyWhenApplicable() {
        var seller = new Seller(UUID.randomUUID(), SellerBusinessDetails.builder()
                .legalName("Supplier").displayName("Supplier").sellerType(SellerType.FARMER).build(), now);
        var documents = List.of(verified(SellerDocumentType.PAN_CARD, "ABCDE1234F", null),
                verified(SellerDocumentType.ADDRESS_PROOF, null, null));
        SellerDocumentPolicy.requireVerified(seller, documents, false, false, now);
        assertThatThrownBy(() -> SellerDocumentPolicy.requireVerified(seller, documents, true, false, now))
                .isInstanceOf(SellerException.class);
        assertThatThrownBy(() -> SellerDocumentPolicy.requireVerified(seller, documents, false, true, now))
                .isInstanceOf(SellerException.class);
    }

    private SellerDocument verified(SellerDocumentType type, String number, Instant expiry) {
        var document = new SellerDocument(sellerId, type, new SellerDocumentUpload("key", number, expiry),
                UUID.randomUUID(), "fingerprint", now);
        document.activate(now);
        document.verify(UUID.randomUUID(), now);
        return document;
    }
}
