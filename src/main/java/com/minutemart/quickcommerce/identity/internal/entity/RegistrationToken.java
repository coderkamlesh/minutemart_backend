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
@Table(name = "registration_token", schema = "identity")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RegistrationToken {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Column(name = "token_hash", nullable = false, unique = true, length = 255)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public RegistrationToken(UUID accountId, String tokenHash, Instant expiresAt, Instant createdAt) {
        this.accountId = Objects.requireNonNull(accountId, "Account ID is required.");
        if (tokenHash == null || tokenHash.isBlank()) {
            throw new IllegalArgumentException("Registration token hash is required.");
        }
        this.tokenHash = tokenHash;
        this.expiresAt = Objects.requireNonNull(expiresAt, "Registration token expiry is required.");
        this.createdAt = Objects.requireNonNull(createdAt, "Registration token creation time is required.");
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(this.expiresAt);
    }

    public boolean isConsumed() {
        return this.consumedAt != null;
    }

    public void markConsumed(Instant now) {
        if (this.consumedAt != null) {
            throw new IllegalStateException("Registration token is already consumed.");
        }
        this.consumedAt = Objects.requireNonNull(now, "Consumption time is required.");
    }
}
