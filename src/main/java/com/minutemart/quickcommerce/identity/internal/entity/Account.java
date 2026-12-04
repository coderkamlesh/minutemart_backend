package com.minutemart.quickcommerce.identity.internal.entity;

import com.minutemart.quickcommerce.identity.internal.enums.AccountStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "account", schema = "identity")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "email", unique = true, length = 254)
    private String email;

    @Column(name = "phone_number", unique = true, length = 16)
    private String phoneNumber;

    @Column(name = "password_hash", length = 255)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private AccountStatus status = AccountStatus.ACTIVE;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    @Column(name = "phone_verified", nullable = false)
    private boolean phoneVerified;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "registration_completed_at")
    private Instant registrationCompletedAt;

    public Account(String email, String phoneNumber, String passwordHash) {
        if ((email == null || email.isBlank()) && (phoneNumber == null || phoneNumber.isBlank())) {
            throw new IllegalArgumentException("An email address or phone number is required.");
        }
        this.email = email == null || email.isBlank() ? null : email;
        this.phoneNumber = phoneNumber == null || phoneNumber.isBlank() ? null : phoneNumber;
        this.passwordHash = passwordHash;
    }

    public boolean isActive() {
        return this.status == AccountStatus.ACTIVE;
    }

    public boolean isRegistrationCompleted() {
        return this.registrationCompletedAt != null;
    }

    public void markPhoneVerified() {
        this.phoneVerified = true;
    }

    public void recordLogin(Instant now) {
        this.lastLoginAt = now;
    }

    public void completeRegistration(Instant now) {
        if (this.registrationCompletedAt == null) {
            this.registrationCompletedAt = now;
        }
    }
}
