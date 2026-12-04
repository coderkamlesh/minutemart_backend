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

@Entity(name = "IdentitySession")
@Table(name = "session", schema = "identity")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Session {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(name = "refresh_token_hash", nullable = false, unique = true, length = 255)
    private String refreshTokenHash;

    @Column(name = "device_id", length = 255)
    private String deviceId;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "revocation_reason", length = 64)
    private String revocationReason;

    public Session(UUID accountId, String refreshTokenHash, String deviceId,
                   String ipAddress, Instant expiresAt, Instant createdAt) {
        this.accountId = Objects.requireNonNull(accountId, "Account ID is required.");
        if (refreshTokenHash == null || refreshTokenHash.isBlank()) {
            throw new IllegalArgumentException("Refresh token hash is required.");
        }
        this.refreshTokenHash = refreshTokenHash;
        this.deviceId = deviceId;
        this.ipAddress = ipAddress;
        this.expiresAt = Objects.requireNonNull(expiresAt, "Session expiry is required.");
        this.createdAt = Objects.requireNonNull(createdAt, "Session creation time is required.");
    }

    public boolean isRevoked() {
        return this.revokedAt != null;
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(this.expiresAt);
    }

    public void rotateRefreshTokenHash(String newRefreshTokenHash) {
        if (newRefreshTokenHash == null || newRefreshTokenHash.isBlank()) {
            throw new IllegalArgumentException("Refresh token hash is required.");
        }
        this.refreshTokenHash = newRefreshTokenHash;
    }

    public void revoke(Instant now, String reason) {
        if (this.revokedAt == null) {
            this.revokedAt = Objects.requireNonNull(now, "Revocation time is required.");
            this.revocationReason = reason;
        }
    }
}
