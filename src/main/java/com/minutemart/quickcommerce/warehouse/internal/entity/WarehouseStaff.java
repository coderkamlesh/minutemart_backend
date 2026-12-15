package com.minutemart.quickcommerce.warehouse.internal.entity;

import com.minutemart.quickcommerce.warehouse.internal.enums.StaffDesignation;
import com.minutemart.quickcommerce.warehouse.internal.enums.StaffStatus;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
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
@Table(name = "warehouse_staff", schema = "warehouse")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WarehouseStaff {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "warehouse_id", nullable = false, updatable = false)
    private UUID warehouseId;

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

    public WarehouseStaff(UUID warehouseId, UUID accountId, StaffDesignation designation, UUID actor) {
        this.warehouseId = warehouseId;
        this.accountId = accountId;
        this.designation = designation;
        status = StaffStatus.ACTIVE;
        createdBy = actor;
        recordChange(actor);
        createdAt = updatedAt;
    }

    public void changeDesignation(StaffDesignation target, UUID actor) {
        if (designation == target) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.STAFF_TRANSITION_INVALID);
        }
        designation = target;
        recordChange(actor);
    }

    public void changeStatus(StaffStatus target, UUID actor) {
        if (status == target) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.STAFF_TRANSITION_INVALID);
        }
        status = target;
        recordChange(actor);
    }

    private void recordChange(UUID actor) {
        updatedBy = actor;
        updatedAt = Instant.now();
    }
}
