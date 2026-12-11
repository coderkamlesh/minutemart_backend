package com.minutemart.quickcommerce.customer.internal.entity;

import com.minutemart.quickcommerce.customer.internal.enums.ProfileImageState;
import com.minutemart.quickcommerce.shared.media.MediaException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "profile_image_attachment", schema = "customer")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProfileImageAttachment {
    @Id private UUID id;
    @Column(name = "account_id", nullable = false) private UUID accountId;
    @Column(name = "storage_object_id", nullable = false) private UUID storageObjectId;
    @Column(name = "idempotency_key", nullable = false, length = 128) private String idempotencyKey;
    @Column(nullable = false, length = 64) private String fingerprint;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32)
    private ProfileImageState state;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "retry_at", nullable = false) private Instant retryAt;

    public ProfileImageAttachment(UUID accountId, UUID storageObjectId, String key, String fingerprint, Instant now) {
        this.id = UUID.randomUUID();
        this.accountId = accountId;
        this.storageObjectId = storageObjectId;
        this.idempotencyKey = key;
        this.fingerprint = fingerprint;
        this.state = ProfileImageState.STAGED;
        this.createdAt = now;
        this.retryAt = now;
    }

    public void verifyReplay(String fingerprint) {
        if (!this.fingerprint.equals(fingerprint) || state == ProfileImageState.DELETE_PENDING
                || state == ProfileImageState.DELETED) { throw MediaException.conflict(); }
    }
    public void publish() {
        if (state != ProfileImageState.STAGED) { throw MediaException.conflict(); }
        this.state = ProfileImageState.PUBLISHED;
    }
    public void retire(Instant now) {
        if (state != ProfileImageState.DELETED) {
            this.state = ProfileImageState.DELETE_PENDING;
            this.retryAt = now;
        }
    }
    public void deleted() { this.state = ProfileImageState.DELETED; }
    public void retryLater(Instant when) { this.retryAt = when; }
}
