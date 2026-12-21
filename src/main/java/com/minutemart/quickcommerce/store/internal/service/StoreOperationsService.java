package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.store.api.StoreOperationsApi;
import com.minutemart.quickcommerce.store.internal.dto.OrderIntake;
import com.minutemart.quickcommerce.store.internal.dto.StoreActor;
import com.minutemart.quickcommerce.store.internal.entity.DarkStore;
import com.minutemart.quickcommerce.store.internal.entity.StoreOperationalHistory;
import com.minutemart.quickcommerce.store.internal.repository.DarkStoreRepository;
import com.minutemart.quickcommerce.store.internal.repository.StoreOperationalHistoryRepository;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class StoreOperationsService implements StoreOperationsApi {
    private final StoreStaffAccess access;
    private final StoreSchedules schedules;
    private final DarkStoreRepository stores;
    private final StoreOperationalHistoryRepository history;

    @Override
    @Transactional(readOnly = true)
    public boolean canAcceptOrders(UUID storeId) {
        return stores.findById(storeId).filter(DarkStore::isAcceptingOrders)
                .map(store -> status(store, schedules.load(store, false)).eligible()).orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public Set<UUID> acceptingStoreIds(Set<UUID> storeIds) {
        if (storeIds.isEmpty()) {
            return Set.of();
        }
        var candidates = stores.findAllById(storeIds).stream().filter(DarkStore::isAcceptingOrders).toList();
        var current = schedules.loadCurrent(candidates);
        return candidates.stream()
                .filter(store -> status(store, current.get(store.getId())).eligible())
                .map(DarkStore::getId)
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean exists(UUID storeId) {
        return storeId != null && stores.existsById(storeId);
    }

    public OrderIntake get(UUID id, StoreActor actor) {
        var store = access.lockForManagement(id, actor);
        return status(store, schedules.load(store, false));
    }

    public OrderIntake change(UUID id, StoreActor actor, long version, boolean enabled, String reason) {
        var store = access.lockForManagement(id, actor);
        StoreLocations.requireVersion(store.getVersion(), version);
        var snapshot = schedules.load(store, false);
        if (enabled) {
            snapshot.calendar().requireWeek();
        }
        store.changeOrderIntake(enabled, actor.accountId());
        stores.flush();
        history.save(StoreOperationalHistory.orderIntake(store, reason));
        return status(store, snapshot);
    }

    private static OrderIntake status(DarkStore store, StoreSchedules.Snapshot snapshot) {
        boolean open = snapshot.calendar().openAt(snapshot.now());
        return OrderIntake.builder()
                .storeVersion(store.getVersion())
                .timezone(store.getTimezone())
                .acceptingOrders(store.isAcceptingOrders())
                .openNow(open)
                .eligible(store.canAcceptOrders(open))
                .build();
    }
}
