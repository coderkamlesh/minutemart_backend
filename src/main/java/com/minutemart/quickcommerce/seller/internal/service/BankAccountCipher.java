package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.config.SellerBankProperties;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import org.springframework.stereotype.Component;

@Component
final class BankAccountCipher {
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private final SecureRandom random = new SecureRandom();
    private final SellerBankProperties properties;

    BankAccountCipher(SellerBankProperties properties) {
        this.properties = properties;
    }

    String encrypt(UUID sellerId, String number) {
        byte[] nonce = new byte[NONCE_BYTES];
        random.nextBytes(nonce);
        byte[] plain = number.getBytes(StandardCharsets.US_ASCII);
        try {
            byte[] ciphertext = cipher(Cipher.ENCRYPT_MODE, sellerId, nonce).doFinal(plain);
            byte[] payload = Arrays.copyOf(nonce, NONCE_BYTES + ciphertext.length);
            System.arraycopy(ciphertext, 0, payload, NONCE_BYTES, ciphertext.length);
            return Base64.getEncoder().encodeToString(payload);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Bank account encryption failed.", ex);
        } finally {
            Arrays.fill(plain, (byte) 0);
        }
    }

    boolean matches(UUID sellerId, String encrypted, String supplied) {
        byte[] payload = Base64.getDecoder().decode(encrypted);
        byte[] candidate = supplied.getBytes(StandardCharsets.US_ASCII);
        byte[] plain = null;
        try {
            Cipher cipher = cipher(Cipher.DECRYPT_MODE, sellerId, Arrays.copyOf(payload, NONCE_BYTES));
            plain = cipher.doFinal(payload, NONCE_BYTES, payload.length - NONCE_BYTES);
            return MessageDigest.isEqual(plain, candidate);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Bank account authentication failed.", ex);
        } finally {
            if (plain != null) { Arrays.fill(plain, (byte) 0); }
            Arrays.fill(candidate, (byte) 0);
        }
    }

    private Cipher cipher(int mode, UUID sellerId, byte[] nonce) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, properties.encryptionKey(), new GCMParameterSpec(TAG_BITS, nonce));
        cipher.updateAAD(("seller.bank:" + sellerId).getBytes(StandardCharsets.US_ASCII));
        return cipher;
    }
}
