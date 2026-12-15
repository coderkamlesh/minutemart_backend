package com.minutemart.quickcommerce.store.internal.entity;

import com.minutemart.quickcommerce.store.internal.dto.DarkStoreDetails;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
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
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "dark_store", schema = "store")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DarkStore {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, updatable = false, length = 32)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, length = 255)
    private String address;

    @Column(nullable = false, length = 100)
    private String city;

    @Column(nullable = false, length = 100)
    private String state;

    @Column(name = "postal_code", nullable = false, length = 6)
    private String postalCode;

    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal longitude;

    @Column(name = "storage_capacity_m3", nullable = false, precision = 15, scale = 3)
    private BigDecimal storageCapacityM3;

    @Column(name = "replenishment_warehouse_id", nullable = false)
    private UUID replenishmentWarehouseId;

    @Column(nullable = false, updatable = false, length = 64)
    private String timezone = "Asia/Kolkata";

    @Column(name = "accepting_orders", nullable = false)
    private boolean acceptingOrders;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DarkStoreStatus status;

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

    public DarkStore(String code, DarkStoreDetails details, UUID actor) {
        this.code = code;
        status = DarkStoreStatus.DRAFT;
        createdBy = actor;
        update(details, actor);
        createdAt = updatedAt;
    }

    public void update(DarkStoreDetails details, UUID actor) {
        replenishmentWarehouseId = details.replenishmentWarehouseId();
        name = details.name().strip();
        address = details.address().strip();
        city = details.city().strip();
        state = details.state().strip();
        postalCode = details.postalCode().strip();
        latitude = details.latitude();
        longitude = details.longitude();
        storageCapacityM3 = details.storageCapacityM3();
        recordChange(actor);
    }

    public void changeStatus(DarkStoreStatus target, UUID actor) {
        status.requireTransitionTo(target);
        status = target;
        if (target == DarkStoreStatus.INACTIVE) {
            acceptingOrders = false;
        }
        recordChange(actor);
    }

    public void scheduleChanged(UUID actor) {
        recordChange(actor);
    }

    public void changeOrderIntake(boolean enabled, UUID actor) {
        if (status != DarkStoreStatus.ACTIVE || acceptingOrders == enabled) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.ORDER_INTAKE_INVALID);
        }
        acceptingOrders = enabled;
        recordChange(actor);
    }

    public boolean canAcceptOrders(boolean openNow) {
        return status == DarkStoreStatus.ACTIVE && acceptingOrders && openNow;
    }

    private void recordChange(UUID actor) {
        updatedBy = actor;
        updatedAt = Instant.now();
    }
}
