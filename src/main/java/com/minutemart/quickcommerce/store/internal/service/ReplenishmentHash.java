package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentDraft;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

final class ReplenishmentHash {
    private ReplenishmentHash() {}

    static String of(ReplenishmentDraft request) {
        var canonical = new StringBuilder(request.priority().name());
        for (var line : request.lines()) {
            canonical.append('|').append(line.skuId()).append(':').append(line.requestedQuantity());
        }
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable.", ex);
        }
    }
}
