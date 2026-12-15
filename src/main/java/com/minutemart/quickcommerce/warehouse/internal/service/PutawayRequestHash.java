package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.dto.CreatePutawayRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

final class PutawayRequestHash {
    private PutawayRequestHash() {}

    static String of(CreatePutawayRequest request) {
        var canonical = new StringBuilder().append(request.goodsReceiptId());
        for (var line : request.lines()) {
            canonical.append('|').append(line.goodsReceiptItemId()).append(':')
                    .append(line.binId()).append(':').append(line.quantity());
        }
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable.", ex);
        }
    }
}
