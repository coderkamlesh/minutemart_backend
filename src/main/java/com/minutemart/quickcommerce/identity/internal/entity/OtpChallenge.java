package com.minutemart.quickcommerce.identity.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "otp_challenge", schema = "identity")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OtpChallenge {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "destination", nullable = false, length = 254)
    private String destination;

    @Column(name = "code_hash", nullable = false, length = 255)
    private String codeHash;

    @Column(name = "purpose", nullable = false, length = 64)
    private String purpose;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    public OtpChallenge(String destination, String codeHash, String purpose, Instant expiresAt) {
        if (destination == null || destination.isBlank()) {
            throw new IllegalArgumentException("OTP destination is required.");
        }
        if (codeHash == null || codeHash.isBlank()) {
            throw new IllegalArgumentException("OTP code hash is required.");
        }
        if (purpose == null || purpose.isBlank()) {
            throw new IllegalArgumentException("OTP purpose is required.");
        }
        this.destination = destination;
        this.codeHash = codeHash;
        this.purpose = purpose;
        this.expiresAt = Objects.requireNonNull(expiresAt, "OTP expiry is required.");
    }
}
