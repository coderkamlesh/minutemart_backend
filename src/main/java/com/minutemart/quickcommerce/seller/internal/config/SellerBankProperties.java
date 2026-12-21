package com.minutemart.quickcommerce.seller.internal.config;

import jakarta.validation.constraints.NotNull;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("seller.bank")
public final class SellerBankProperties {
    @NotNull
    private final SecretKey encryptionKey;

    public SellerBankProperties(String encryptionKey) {
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(encryptionKey == null ? "" : encryptionKey);
        } catch (IllegalArgumentException ex) {
            throw invalidKey();
        }
        try {
            if (decoded.length != 32) {
                throw invalidKey();
            }
            this.encryptionKey = new SecretKeySpec(decoded, "AES");
        } finally {
            Arrays.fill(decoded, (byte) 0);
        }
    }

    public SecretKey encryptionKey() {
        return encryptionKey;
    }

    private static IllegalArgumentException invalidKey() {
        return new IllegalArgumentException("SELLER_BANK_ENCRYPTION_KEY must be Base64-encoded 32-byte key material.");
    }
}
