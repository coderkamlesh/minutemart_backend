package com.minutemart.quickcommerce.store.internal.entity;

import com.minutemart.quickcommerce.store.internal.dto.StockLevels;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "store_assortment", schema = "store")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StoreAssortment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "store_id", nullable = false, updatable = false)
    private UUID storeId;

    @Column(name = "sku_id", nullable = false, updatable = false)
    private UUID skuId;

    @Column(name = "is_listed", nullable = false)
    private boolean listed;

    @Column(name = "reorder_level", nullable = false)
    private long reorderLevel;

    @Column(name = "maximum_stock_level", nullable = false)
    private long maximumStockLevel;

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

    public StoreAssortment(UUID storeId, UUID skuId, StockLevels levels, UUID actor) {
        this.storeId = storeId;
        this.skuId = skuId;
        listed = true;
        createdBy = actor;
        updateLevels(levels, actor);
        createdAt = updatedAt;
    }

    public void updateLevels(StockLevels levels, UUID actor) {
        long reorder = levels.reorderLevel();
        long maximum = levels.maximumStockLevel();
        if (reorder < 0 || maximum < 0 || (listed && reorder >= maximum)) {
            throw new DarkStoreException(HttpStatus.BAD_REQUEST, DarkStoreErrorCode.ASSORTMENT_LEVELS_INVALID);
        }
        reorderLevel = reorder;
        maximumStockLevel = maximum;
        recordChange(actor);
    }

    public void changeListing(boolean target, UUID actor) {
        if (listed == target || (target && reorderLevel >= maximumStockLevel)) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.ASSORTMENT_TRANSITION_INVALID);
        }
        listed = target;
        recordChange(actor);
    }

    private void recordChange(UUID actor) {
        updatedBy = actor;
        updatedAt = Instant.now();
    }
}
