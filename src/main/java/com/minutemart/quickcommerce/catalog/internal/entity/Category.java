package com.minutemart.quickcommerce.catalog.internal.entity;

import com.minutemart.quickcommerce.catalog.internal.enums.CatalogStatus;
import com.minutemart.quickcommerce.shared.media.ExternalMediaUrl;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "category", schema = "catalog")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "parent_id")
    private UUID parentId;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "slug", nullable = false, unique = true, length = 140)
    private String slug;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "image_url", length = 512)
    private String imageUrl;

    @Column(name = "media_attachment_id")
    private UUID mediaAttachmentId;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private CatalogStatus status = CatalogStatus.ACTIVE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Category(
            UUID parentId,
            String name,
            String slug,
            String description,
            String imageUrl,
            int displayOrder,
            CatalogStatus status,
            Instant now) {
        this.parentId = parentId;
        this.name = normalizeRequired(name, "Category name is required.");
        this.slug = normalizeSlug(slug);
        this.description = normalizeOptional(description);
        ExternalMediaUrl.validate(imageUrl);
        this.imageUrl = normalizeOptional(imageUrl);
        this.displayOrder = displayOrder;
        this.status = status == null ? CatalogStatus.ACTIVE : status;
        Instant timestamp = Objects.requireNonNull(now, "Timestamp is required.");
        this.createdAt = timestamp;
        this.updatedAt = timestamp;
    }

    public void update(
            UUID parentId,
            String name,
            String slug,
            String description,
            String imageUrl,
            int displayOrder,
            CatalogStatus status,
            Instant now) {
        this.parentId = parentId;
        this.name = normalizeRequired(name, "Category name is required.");
        this.slug = normalizeSlug(slug);
        this.description = normalizeOptional(description);
        if (!ExternalMediaUrl.isCurrent(imageUrl, getImageUrl(), mediaAttachmentId != null)) {
            ExternalMediaUrl.validateReplacement(imageUrl, getImageUrl());
            this.imageUrl = normalizeOptional(imageUrl);
            this.mediaAttachmentId = null;
        }
        this.displayOrder = displayOrder;
        this.status = status == null ? this.status : status;
        this.updatedAt = Objects.requireNonNull(now, "Timestamp is required.");
    }

    public String getImageUrl() {
        return mediaAttachmentId == null ? imageUrl
                : "/api/v1/catalog/_managed-media/categories/" + id + "/" + mediaAttachmentId;
    }

    public void attachImage(UUID attachmentId, Instant now) {
        this.mediaAttachmentId = Objects.requireNonNull(attachmentId);
        this.imageUrl = null;
        this.updatedAt = now;
    }

    public void clearImage(Instant now) {
        this.mediaAttachmentId = null;
        this.imageUrl = null;
        this.updatedAt = now;
    }

    private static String normalizeRequired(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    private static String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static String normalizeSlug(String slug) {
        return normalizeRequired(slug, "Category slug is required.").toLowerCase(Locale.ROOT);
    }
}
