package com.minutemart.quickcommerce.store.internal.entity;

import com.minutemart.quickcommerce.store.internal.enums.StoreOperation;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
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
@Table(name = "store_operational_history", schema = "store")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StoreOperationalHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "store_id", nullable = false)
    private UUID storeId;

    @Column(name = "store_version", nullable = false)
    private long storeVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private StoreOperation action;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 16)
    private DarkStoreStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 16)
    private DarkStoreStatus newStatus;

    @Column(name = "accepting_orders", nullable = false)
    private boolean acceptingOrders;

    @Column(length = 500)
    private String reason;

    @Column(name = "changed_by", nullable = false)
    private UUID changedBy;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    public StoreOperationalHistory(DarkStore store, DarkStoreStatus previous) {
        this(store, previous, switch (store.getStatus()) {
            case DRAFT -> StoreOperation.CREATED;
            case ACTIVE -> StoreOperation.ACTIVATED;
            case INACTIVE -> StoreOperation.DEACTIVATED;
        }, null);
    }

    public static StoreOperationalHistory orderIntake(DarkStore store, String reason) {
        var operation = store.isAcceptingOrders() ? StoreOperation.ORDERS_RESUMED : StoreOperation.ORDERS_PAUSED;
        return new StoreOperationalHistory(store, store.getStatus(), operation, reason.strip());
    }

    private StoreOperationalHistory(DarkStore store, DarkStoreStatus previous, StoreOperation operation, String reason) {
        storeId = store.getId();
        storeVersion = store.getVersion();
        previousStatus = previous;
        newStatus = store.getStatus();
        action = operation;
        this.reason = reason;
        acceptingOrders = store.isAcceptingOrders();
        changedBy = store.getUpdatedBy();
        changedAt = store.getUpdatedAt();
    }
}
