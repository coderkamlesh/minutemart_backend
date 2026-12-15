package com.minutemart.quickcommerce.store.internal.entity;

import com.minutemart.quickcommerce.store.internal.enums.StaffDesignation;
import com.minutemart.quickcommerce.store.internal.enums.StaffStatus;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "store_staff", schema = "store")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StoreStaff {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "store_id", nullable = false, updatable = false)
    private UUID storeId;

    @Column(name = "account_id", nullable = false, updatable = false)
    private UUID accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private StaffDesignation designation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private StaffStatus status;

    @Column(name = "created_by", nullable = false, updatable = false)
    private UUID createdBy;

    @Column(name = "updated_by", nullable = false)
    private UUID updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    public StoreStaff(UUID storeId, UUID accountId, StaffDesignation designation, UUID actor) {
        this.storeId = storeId;
        this.accountId = accountId;
        this.designation = designation;
        status = StaffStatus.ACTIVE;
        createdBy = actor;
        recordChange(actor);
        createdAt = updatedAt;
    }

    public void changeDesignation(StaffDesignation target, UUID actor) {
        if (designation == target) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.STAFF_TRANSITION_INVALID);
        }
        designation = target;
        recordChange(actor);
    }

    public void changeStatus(StaffStatus target, UUID actor) {
        if (status == target) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.STAFF_TRANSITION_INVALID);
        }
        status = target;
        recordChange(actor);
    }

    private void recordChange(UUID actor) {
        updatedBy = actor;
        updatedAt = Instant.now();
    }
}
