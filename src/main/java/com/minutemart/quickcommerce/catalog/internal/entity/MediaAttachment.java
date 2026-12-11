package com.minutemart.quickcommerce.catalog.internal.entity;

import com.minutemart.quickcommerce.catalog.internal.enums.MediaAttachmentState;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaOwnerType;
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

/** Durable attachment intent; retained after unlink so remote deletion can recover. */
@Entity
@Table(name = "media_attachment", schema = "catalog")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MediaAttachment {
    @Id private UUID id;
    @Enumerated(EnumType.STRING) @Column(name = "owner_type", nullable = false, length = 16)
    private MediaOwnerType ownerType;
    @Column(name = "owner_id", nullable = false) private UUID ownerId;
    @Column(name = "storage_object_id", nullable = false) private UUID storageObjectId;
    @Column(name = "idempotency_key", nullable = false, length = 128) private String idempotencyKey;
    @Column(nullable = false, length = 64) private String fingerprint;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32)
    private MediaAttachmentState state;
    @Column(name = "alt_text", length = 255) private String altText;
    @Column(name = "display_order", nullable = false) private int displayOrder;
    @Column(name = "make_primary", nullable = false) private boolean makePrimary;
    @Column(name = "image_id") private UUID imageId;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "retry_at", nullable = false) private Instant retryAt;

    public MediaAttachment(MediaOwnerType type, UUID ownerId, UUID storageObjectId,
            String key, String fingerprint, String altText, int displayOrder, boolean primary, Instant now) {
        this.id = UUID.randomUUID();
        this.ownerType = type;
        this.ownerId = ownerId;
        this.storageObjectId = storageObjectId;
        this.idempotencyKey = key;
        this.fingerprint = fingerprint;
        this.altText = altText;
        this.displayOrder = displayOrder;
        this.makePrimary = primary;
        this.state = MediaAttachmentState.STAGED;
        this.createdAt = now;
        this.retryAt = now;
    }

    public void verifyReplay(String requestedFingerprint) {
        if (!fingerprint.equals(requestedFingerprint)
                || state == MediaAttachmentState.DELETE_PENDING || state == MediaAttachmentState.DELETED) {
            throw MediaException.conflict();
        }
    }
    public void publish(UUID imageId) {
        if (state != MediaAttachmentState.STAGED) { throw MediaException.conflict(); }
        this.imageId = imageId;
        this.state = MediaAttachmentState.PUBLISHED;
    }
    public void retire(Instant now) {
        if (state != MediaAttachmentState.DELETED) {
            this.state = MediaAttachmentState.DELETE_PENDING;
            this.retryAt = now;
        }
    }
    public void deleted() { this.state = MediaAttachmentState.DELETED; }
    public void retryLater(Instant when) { this.retryAt = when; }
}
