package com.minutemart.quickcommerce.catalog.internal.entity;

import com.minutemart.quickcommerce.shared.media.ExternalMediaUrl;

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
@Table(name = "sku_image", schema = "catalog")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SkuImage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "sku_id", nullable = false, updatable = false)
    private UUID skuId;

    @Column(name = "image_url", length = 512)
    private String imageUrl;

    @Column(name = "media_attachment_id")
    private UUID mediaAttachmentId;

    @Column(name = "alt_text", length = 255)
    private String altText;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(name = "is_primary", nullable = false)
    private boolean primaryImage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public SkuImage(
            UUID skuId,
            String imageUrl,
            String altText,
            int displayOrder,
            boolean primaryImage,
            Instant now) {
        this(skuId, imageUrl, null, altText, displayOrder, primaryImage, now);
    }

    private SkuImage(UUID skuId, String imageUrl, UUID attachmentId, String altText,
            int displayOrder, boolean primaryImage, Instant now) {
        this.skuId = Objects.requireNonNull(skuId, "SKU ID is required.");
        if (attachmentId == null && (imageUrl == null || imageUrl.isBlank())) {
            throw new IllegalArgumentException("Image URL is required.");
        }
        ExternalMediaUrl.validate(imageUrl);
        this.imageUrl = imageUrl == null ? null : imageUrl.trim();
        this.mediaAttachmentId = attachmentId;
        this.altText = (altText == null || altText.isBlank()) ? null : altText.trim();
        this.displayOrder = displayOrder;
        this.primaryImage = primaryImage;
        Instant timestamp = Objects.requireNonNull(now, "Timestamp is required.");
        this.createdAt = timestamp;
        this.updatedAt = timestamp;
    }

    public static SkuImage managed(UUID skuId, UUID attachmentId, String altText,
            int displayOrder, boolean primary, Instant now) {
        return new SkuImage(skuId, null, Objects.requireNonNull(attachmentId), altText, displayOrder, primary, now);
    }

    public String getImageUrl() {
        return mediaAttachmentId == null ? imageUrl : managedPath(skuId, id);
    }

    public static String managedPath(UUID skuId, UUID imageId) {
        return "/api/v1/catalog/_managed-media/skus/" + skuId + "/images/" + imageId;
    }

    public void markPrimary(Instant now) {
        this.primaryImage = true;
        this.updatedAt = Objects.requireNonNull(now, "Timestamp is required.");
    }

    public void unmarkPrimary(Instant now) {
        this.primaryImage = false;
        this.updatedAt = Objects.requireNonNull(now, "Timestamp is required.");
    }
}
