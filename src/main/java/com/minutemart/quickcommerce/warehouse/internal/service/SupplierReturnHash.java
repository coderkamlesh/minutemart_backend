package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.dto.CreateSupplierReturnRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

final class SupplierReturnHash {
    private SupplierReturnHash() {}

    static String of(CreateSupplierReturnRequest request) {
        var canonical = new StringBuilder().append(request.goodsReceiptId());
        for (var line : request.lines()) {
            var reason = line.reason().strip();
            canonical.append('|').append(line.goodsReceiptItemId()).append(':')
                    .append(line.quantity()).append(':').append(reason.length()).append(':').append(reason);
        }
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable.", ex);
        }
    }
}
