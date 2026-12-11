package com.minutemart.quickcommerce.customer.internal.entity;

import com.minutemart.quickcommerce.customer.internal.enums.CustomerStatus;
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
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "customer", schema = "customer")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "account_id", nullable = false, unique = true, updatable = false)
    private UUID accountId;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", length = 100)
    private String lastName;

    @Column(name = "profile_image_url", length = 512)
    private String profileImageUrl;

    @Column(name = "profile_image_attachment_id")
    private UUID profileImageAttachmentId;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private CustomerStatus status = CustomerStatus.ACTIVE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Customer(UUID accountId, String firstName, String lastName, LocalDate dateOfBirth, Instant now) {
        this.accountId = Objects.requireNonNull(accountId, "Account ID is required.");
        this.firstName = normalizeRequiredName(firstName);
        this.lastName = normalizeOptionalName(lastName);
        this.dateOfBirth = Objects.requireNonNull(dateOfBirth, "Date of birth is required.");
        Instant timestamp = Objects.requireNonNull(now, "Timestamp is required.");
        this.createdAt = timestamp;
        this.updatedAt = timestamp;
    }

    public void updateRegistrationDetails(String firstName, String lastName, LocalDate dateOfBirth, Instant now) {
        this.firstName = normalizeRequiredName(firstName);
        this.lastName = normalizeOptionalName(lastName);
        this.dateOfBirth = Objects.requireNonNull(dateOfBirth, "Date of birth is required.");
        this.updatedAt = Objects.requireNonNull(now, "Timestamp is required.");
    }

    public void updateProfile(
            String firstName,
            String lastName,
            LocalDate dateOfBirth,
            String profileImageUrl,
            Instant now) {
        this.firstName = normalizeRequiredName(firstName);
        this.lastName = normalizeOptionalName(lastName);
        this.dateOfBirth = Objects.requireNonNull(dateOfBirth, "Date of birth is required.");
        if (!ExternalMediaUrl.isCurrent(profileImageUrl, getProfileImageUrl(), profileImageAttachmentId != null)) {
            ExternalMediaUrl.validateReplacement(profileImageUrl, getProfileImageUrl());
            this.profileImageUrl = normalizeOptionalUrl(profileImageUrl);
            this.profileImageAttachmentId = null;
        }
        this.updatedAt = Objects.requireNonNull(now, "Timestamp is required.");
    }

    public String getProfileImageUrl() {
        return profileImageAttachmentId == null ? profileImageUrl
                : "/api/v1/customer/profile/_managed-media/" + profileImageAttachmentId;
    }

    public void attachProfileImage(UUID attachmentId, Instant now) {
        this.profileImageAttachmentId = Objects.requireNonNull(attachmentId);
        this.profileImageUrl = null;
        this.updatedAt = now;
    }

    public void clearProfileImage(Instant now) {
        this.profileImageAttachmentId = null;
        this.profileImageUrl = null;
        this.updatedAt = now;
    }

    private static String normalizeRequiredName(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("First name is required.");
        }
        return value.trim();
    }

    private static String normalizeOptionalName(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static String normalizeOptionalUrl(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
