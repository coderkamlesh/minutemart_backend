package com.minutemart.quickcommerce.store.internal.entity;

import com.minutemart.quickcommerce.store.internal.dto.BinDetails;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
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
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "store_bin", schema = "store")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StoreBin {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "zone_id", nullable = false, updatable = false)
    private UUID zoneId;

    @Column(name = "bin_code", nullable = false, updatable = false, length = 32)
    private String binCode;

    @Column(name = "capacity_m3", nullable = false, precision = 15, scale = 3)
    private BigDecimal capacityM3;

    @Column(name = "occupied_volume_m3", nullable = false, precision = 27, scale = 15)
    private BigDecimal occupiedVolumeM3 = BigDecimal.ZERO;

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

    public StoreBin(UUID zoneId, String binCode, BinDetails details, UUID actor) {
        this.zoneId = zoneId;
        this.binCode = binCode;
        status = DarkStoreStatus.DRAFT;
        createdBy = actor;
        update(details, actor);
        createdAt = updatedAt;
    }

    public void update(BinDetails details, UUID actor) {
        if (details.capacityM3().compareTo(occupiedVolumeM3) < 0) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.BIN_CAPACITY_EXCEEDED);
        }
        capacityM3 = details.capacityM3();
        recordChange(actor);
    }

    public void adjustVolume(BigDecimal delta, UUID actor) {
        var next = occupiedVolumeM3.add(delta);
        if (next.signum() < 0 || next.compareTo(capacityM3) > 0) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.BIN_CAPACITY_EXCEEDED);
        }
        occupiedVolumeM3 = next;
        recordChange(actor);
    }

    public void changeStatus(DarkStoreStatus target, UUID actor) {
        status.requireTransitionTo(target);
        if (target == DarkStoreStatus.INACTIVE && occupiedVolumeM3.signum() > 0) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.BIN_OCCUPIED);
        }
        status = target;
        recordChange(actor);
    }

    private void recordChange(UUID actor) {
        updatedBy = actor;
        updatedAt = Instant.now();
    }
}
