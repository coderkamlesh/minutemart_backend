package com.minutemart.quickcommerce.store.internal.entity;

import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.store.internal.dto.ZoneDetails;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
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

@Entity
@Table(name = "store_zone", schema = "store")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StoreZone {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "store_id", nullable = false, updatable = false)
    private UUID storeId;

    @Column(nullable = false, updatable = false, length = 32)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "storage_type", nullable = false, length = 16)
    private StorageType storageType;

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

    public StoreZone(UUID storeId, String code, ZoneDetails details, UUID actor) {
        this.storeId = storeId;
        this.code = code;
        status = DarkStoreStatus.DRAFT;
        createdBy = actor;
        update(details, actor);
        createdAt = updatedAt;
    }

    public void update(ZoneDetails details, UUID actor) {
        name = details.name().strip();
        storageType = details.storageType();
        recordChange(actor);
    }

    public void changeStatus(DarkStoreStatus target, UUID actor) {
        status.requireTransitionTo(target);
        status = target;
        recordChange(actor);
    }

    private void recordChange(UUID actor) {
        updatedBy = actor;
        updatedAt = Instant.now();
    }
}
