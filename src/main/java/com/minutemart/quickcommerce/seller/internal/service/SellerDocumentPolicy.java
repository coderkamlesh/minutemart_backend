package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import com.minutemart.quickcommerce.seller.internal.entity.SellerDocument;
import com.minutemart.quickcommerce.seller.internal.enums.SellerDocumentType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import org.springframework.http.HttpStatus;

final class SellerDocumentPolicy {
    private SellerDocumentPolicy() {}

    static boolean matches(Seller seller, SellerDocumentType type, String number, Instant expiry) {
        return switch (type) {
            case PAN_CARD -> number != null && number.matches("[A-Z]{5}[0-9]{4}[A-Z]")
                    && (seller.getPanNumber() == null || seller.getPanNumber().equals(number))
                    && (seller.getGstNumber() == null || seller.getGstNumber().startsWith(number, 2));
            case GST_CERTIFICATE -> number != null && number.equals(seller.getGstNumber());
            case FSSAI_LICENSE -> number != null && number.matches("[0-9]{14}") && expiry != null;
            case BUSINESS_REGISTRATION, ADDRESS_PROOF, CANCELLED_CHEQUE -> true;
        };
    }

    static EnumSet<SellerDocumentType> required(Seller seller, boolean foodSupplier,
            boolean businessRegistrationRequired) {
        var missing = EnumSet.of(SellerDocumentType.PAN_CARD, SellerDocumentType.ADDRESS_PROOF);
        if (seller.getGstNumber() != null) { missing.add(SellerDocumentType.GST_CERTIFICATE); }
        if (foodSupplier) { missing.add(SellerDocumentType.FSSAI_LICENSE); }
        if (businessRegistrationRequired) { missing.add(SellerDocumentType.BUSINESS_REGISTRATION); }
        return missing;
    }

    static void requireVerified(Seller seller, List<SellerDocument> documents, boolean foodSupplier,
            boolean businessRegistrationRequired, Instant now) {
        var missing = required(seller, foodSupplier, businessRegistrationRequired);
        for (var document : documents) {
            if (document.verifiedAt(now) && matches(seller, document.getDocumentType(),
                    document.getDocumentNumber(), document.getExpiresAt())) {
                missing.remove(document.getDocumentType());
            }
        }
        if (!missing.isEmpty()) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.SELLER_DOCUMENTS_REQUIRED);
        }
    }
}
