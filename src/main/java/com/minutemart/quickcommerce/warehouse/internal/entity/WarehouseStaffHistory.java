package com.minutemart.quickcommerce.warehouse.internal.entity;

import com.minutemart.quickcommerce.warehouse.internal.enums.StaffDesignation;
import com.minutemart.quickcommerce.warehouse.internal.enums.StaffStatus;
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
import lombok.NoArgsConstructor;

@Entity
@Table(name = "warehouse_staff_history", schema = "warehouse")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WarehouseStaffHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "staff_id", nullable = false)
    private UUID staffId;

    @Column(name = "staff_version", nullable = false)
    private long staffVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private StaffDesignation designation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private StaffStatus status;

    @Column(name = "changed_by", nullable = false)
    private UUID changedBy;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    public WarehouseStaffHistory(WarehouseStaff staff) {
        staffId = staff.getId();
        staffVersion = staff.getVersion();
        designation = staff.getDesignation();
        status = staff.getStatus();
        changedBy = staff.getUpdatedBy();
        changedAt = staff.getUpdatedAt();
    }
}
