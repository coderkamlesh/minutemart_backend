package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.dto.DispatchRequest;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferReceiptRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

final class TransferRequestHash {
    private TransferRequestHash() {}

    static String dispatch(DispatchRequest request) {
        return digest(request.allocationIds().toString());
    }

    static String receipt(TransferReceiptRequest request) {
        var value = new StringBuilder();
        for (var line : request.lines()) {
            String reason = line.reason() == null ? "" : line.reason().strip();
            value.append(line.dispatchItemId()).append(':').append(line.acceptedQuantity()).append(':')
                    .append(line.damagedQuantity()).append(':').append(line.shortageQuantity()).append(':')
                    .append(reason.length()).append(':').append(reason);
        }
        return digest(value.toString());
    }

    static String digest(String input) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
