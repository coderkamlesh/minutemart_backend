package com.minutemart.quickcommerce.seller.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.seller.internal.config.SellerBankProperties;
import com.minutemart.quickcommerce.seller.internal.dto.BankAccountDetails;
import com.minutemart.quickcommerce.seller.internal.dto.VerifyBankAccountRequest;
import com.minutemart.quickcommerce.seller.internal.enums.BankAccountType;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BankAccountCipherTest {
    @Test
    void encryptionUsesFreshNoncesAndBindsCiphertextToSeller() {
        var cipher = new BankAccountCipher(new SellerBankProperties(key(32)));
        var seller = UUID.randomUUID();
        String number = "000123456789";
        String first = cipher.encrypt(seller, number);
        assertThat(cipher.encrypt(seller, number)).isNotEqualTo(first);
        assertThat(cipher.matches(seller, first, number)).isTrue();
        assertThat(cipher.matches(seller, first, "111123456789")).isFalse();
        assertThatThrownBy(() -> cipher.matches(UUID.randomUUID(), first, number))
                .isInstanceOf(IllegalStateException.class);

        byte[] corrupted = Base64.getDecoder().decode(first);
        corrupted[corrupted.length - 1] ^= 1;
        assertThatThrownBy(() -> cipher.matches(seller, Base64.getEncoder().encodeToString(corrupted), number))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsMissingMalformedAndShortKeysWithoutEchoingTheSecret() {
        assertThatThrownBy(() -> new SellerBankProperties(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SellerBankProperties("not-base64!")).isInstanceOf(IllegalArgumentException.class);
        String shortKey = key(16);
        assertThatThrownBy(() -> new SellerBankProperties(shortKey))
                .isInstanceOf(IllegalArgumentException.class).hasMessageNotContaining(shortKey);
    }

    @Test
    void requestStringsNeverIncludeTheAccountNumber() {
        String number = "001234567890";
        assertThat(new BankAccountDetails("Test", number, BankAccountType.CURRENT, "HDFC0001234").toString())
                .doesNotContain(number);
        assertThat(new VerifyBankAccountRequest(UUID.randomUUID(), 0L, UUID.randomUUID(), number).toString())
                .doesNotContain(number);
    }

    private String key(int length) {
        byte[] key = new byte[length];
        new SecureRandom().nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }
}
