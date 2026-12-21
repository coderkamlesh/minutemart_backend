package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.dto.CreateGoodsReceiptRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

final class ReceiptRequestHash {
    private ReceiptRequestHash() {}

    static String of(CreateGoodsReceiptRequest request) {
        var canonical = new StringBuilder().append(request.purchaseOrderId());
        for (var line : request.lines()) {
            canonical.append('|').append(line.purchaseOrderItemId()).append(':')
                    .append(line.batchNumber().length()).append(':').append(line.batchNumber())
                    .append(':').append(line.manufacturedAt()).append(':').append(line.expiryDate())
                    .append(':').append(line.receivedQuantity());
        }
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable.", ex);
        }
    }
}
