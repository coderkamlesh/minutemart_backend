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

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "request_ip", length = 45, updatable = false)
    private String requestIp;

    public OtpChallenge(String destination, String codeHash, String purpose, Instant expiresAt, Instant createdAt) {
        this(destination, codeHash, purpose, expiresAt, createdAt, null);
    }

    public OtpChallenge(
            String destination,
            String codeHash,
            String purpose,
            Instant expiresAt,
            Instant createdAt,
            String requestIp) {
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
        this.createdAt = Objects.requireNonNull(createdAt, "OTP creation time is required.");
        this.requestIp = requestIp == null || requestIp.isBlank() ? null : requestIp.trim();
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(this.expiresAt);
    }

    public boolean isConsumed() {
        return this.consumedAt != null;
    }

    public boolean isExhausted(int maxAttempts) {
        return this.attempts >= maxAttempts;
    }

    public void recordFailedAttempt() {
        this.attempts++;
    }

    public void markConsumed(Instant now) {
        if (this.consumedAt != null) {
            throw new IllegalStateException("OTP challenge is already consumed.");
        }
        this.consumedAt = Objects.requireNonNull(now, "Consumption time is required.");
    }
}
