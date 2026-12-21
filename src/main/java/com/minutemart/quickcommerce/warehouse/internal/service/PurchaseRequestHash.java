package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.dto.CreatePurchaseOrderRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

final class PurchaseRequestHash {
    private PurchaseRequestHash() {}

    static String of(CreatePurchaseOrderRequest request) {
        var canonical = new StringBuilder().append(request.sellerId()).append('|').append(request.expectedDeliveryAt());
        for (var line : request.lines()) {
            canonical.append('|').append(line.listingId()).append(':').append(line.skuId())
                    .append(':').append(line.listingVersion()).append(':').append(line.orderedQuantity())
                    .append(':').append(line.expectedUnitPrice().stripTrailingZeros().toPlainString());
        }
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable.", ex);
        }
    }
}
