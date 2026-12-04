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
@Table(name = "refresh_token", schema = "identity")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "session_id", nullable = false, updatable = false)
    private UUID sessionId;

    @Column(name = "token_hash", nullable = false, unique = true, length = 255)
    private String tokenHash;

    @Column(name = "issued_at", nullable = false, updatable = false)
    private Instant issuedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    @Column(name = "replaced_by_token_id")
    private UUID replacedByTokenId;

    public RefreshToken(UUID sessionId, String tokenHash, Instant issuedAt, Instant expiresAt) {
        this.sessionId = Objects.requireNonNull(sessionId, "Session ID is required.");
        if (tokenHash == null || tokenHash.isBlank()) {
            throw new IllegalArgumentException("Refresh token hash is required.");
        }
        this.tokenHash = tokenHash;
        this.issuedAt = Objects.requireNonNull(issuedAt, "Issued time is required.");
        this.expiresAt = Objects.requireNonNull(expiresAt, "Expiry time is required.");
    }

    public boolean isConsumed() {
        return this.consumedAt != null;
    }

    public void markConsumed(Instant now, UUID successorTokenId) {
        if (this.consumedAt != null) {
            throw new IllegalStateException("Refresh token is already consumed.");
        }
        this.consumedAt = Objects.requireNonNull(now, "Consumption time is required.");
        this.replacedByTokenId = successorTokenId;
    }
}
