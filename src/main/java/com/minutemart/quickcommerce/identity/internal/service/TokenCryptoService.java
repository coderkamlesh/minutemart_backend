package com.minutemart.quickcommerce.identity.internal.service;

import com.minutemart.quickcommerce.identity.internal.config.OtpProperties;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
public class TokenCryptoService {

    private static final String HMAC_SHA256 = "HmacSHA256";
    private final SecureRandom secureRandom = new SecureRandom();
    private final byte[] otpHmacKey;

    public TokenCryptoService(OtpProperties otpProperties) {
        this.otpHmacKey = otpProperties.hmacSecret().getBytes(StandardCharsets.UTF_8);
    }

    public String generateNumericOtp() {
        int code = secureRandom.nextInt(1_000_000);
        return String.format("%06d", code);
    }

    public String hashOtp(String destination, String otp) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(otpHmacKey, HMAC_SHA256));
            mac.update(destination.getBytes(StandardCharsets.UTF_8));
            mac.update((byte) ':');
            byte[] digest = mac.doFinal(otp.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to compute OTP HMAC.", ex);
        }
    }

    public boolean verifyOtp(String destination, String otp, String expectedHash) {
        if (otp == null || expectedHash == null) {
            return false;
        }
        byte[] computed = hashOtp(destination, otp).getBytes(StandardCharsets.UTF_8);
        byte[] expected = expectedHash.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(computed, expected);
    }

    public String generateOpaqueToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String hashOpaqueToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable.", ex);
        }
    }
}
