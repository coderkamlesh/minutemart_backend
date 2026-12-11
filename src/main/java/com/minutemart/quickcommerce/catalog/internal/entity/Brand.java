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
@Table(name = "brand", schema = "catalog")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Brand {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "slug", nullable = false, unique = true, length = 140)
    private String slug;

    @Column(name = "logo_url", length = 512)
    private String logoUrl;

    @Column(name = "media_attachment_id")
    private UUID mediaAttachmentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private CatalogStatus status = CatalogStatus.ACTIVE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Brand(String name, String slug, String logoUrl, CatalogStatus status, Instant now) {
        this.name = normalizeRequired(name, "Brand name is required.");
        this.slug = normalizeSlug(slug);
        ExternalMediaUrl.validate(logoUrl);
        this.logoUrl = normalizeOptional(logoUrl);
        this.status = status == null ? CatalogStatus.ACTIVE : status;
        Instant timestamp = Objects.requireNonNull(now, "Timestamp is required.");
        this.createdAt = timestamp;
        this.updatedAt = timestamp;
    }

    public void update(String name, String slug, String logoUrl, CatalogStatus status, Instant now) {
        this.name = normalizeRequired(name, "Brand name is required.");
        this.slug = normalizeSlug(slug);
        if (!ExternalMediaUrl.isCurrent(logoUrl, getLogoUrl(), mediaAttachmentId != null)) {
            ExternalMediaUrl.validateReplacement(logoUrl, getLogoUrl());
            this.logoUrl = normalizeOptional(logoUrl);
            this.mediaAttachmentId = null;
        }
        this.status = status == null ? this.status : status;
        this.updatedAt = Objects.requireNonNull(now, "Timestamp is required.");
    }

    public String getLogoUrl() {
        return mediaAttachmentId == null ? logoUrl
                : "/api/v1/catalog/_managed-media/brands/" + id + "/" + mediaAttachmentId;
    }

    public void attachLogo(UUID attachmentId, Instant now) {
        this.mediaAttachmentId = Objects.requireNonNull(attachmentId);
        this.logoUrl = null;
        this.updatedAt = now;
    }

    public void clearLogo(Instant now) {
        this.mediaAttachmentId = null;
        this.logoUrl = null;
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
        return normalizeRequired(slug, "Brand slug is required.").toLowerCase(Locale.ROOT);
    }
}
