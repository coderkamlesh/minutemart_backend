package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.store.internal.dto.CreateDarkStoreRequest;
import com.minutemart.quickcommerce.store.internal.dto.DarkStoreDetails;
import com.minutemart.quickcommerce.store.internal.dto.DarkStorePage;
import com.minutemart.quickcommerce.store.internal.dto.DarkStoreResponse;
import com.minutemart.quickcommerce.store.internal.entity.DarkStore;
import com.minutemart.quickcommerce.store.internal.entity.StoreOperationalHistory;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import com.minutemart.quickcommerce.store.internal.repository.DarkStoreRepository;
import com.minutemart.quickcommerce.store.internal.repository.StoreOperationalHistoryRepository;
import com.minutemart.quickcommerce.warehouse.api.WarehouseEligibilityApi;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class DarkStoreService {
    private final DarkStoreRepository stores;
    private final StoreLocations locations;
    private final StoreCapacity capacity;
    private final StoreOperationalHistoryRepository history;
    private final WarehouseEligibilityApi warehouseEligibility;

    public DarkStoreResponse create(CreateDarkStoreRequest request, UUID actor) {
        requireActiveWarehouse(request.details().replenishmentWarehouseId());
        var store = new DarkStore(request.normalizedCode(), request.details(), actor);
        try {
            stores.saveAndFlush(store);
        } catch (DataIntegrityViolationException ex) {
            if (ex.getMostSpecificCause() instanceof SQLException sql && "23505".equals(sql.getSQLState())
                    && sql.getMessage().contains("uq_store_code")) {
                throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.STORE_CODE_EXISTS);
            }
            throw ex;
        }
        return recordOperation(store, null);
    }

    @Transactional(readOnly = true)
    public DarkStorePage list(DarkStoreStatus status, int page, int size) {
        var result = stores.list(status, DarkStorePaging.request(page, size));
        return new DarkStorePage(result.getContent().stream().map(DarkStoreResponse::from).toList(),
                page, size, result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public DarkStoreResponse get(UUID id) {
        return DarkStoreResponse.from(locations.find(id));
    }

    public DarkStoreResponse update(UUID id, long version, DarkStoreDetails details, UUID actor) {
        var store = current(id, version);
        requireActiveWarehouse(details.replenishmentWarehouseId());
        capacity.requireSpace(id, details.storageCapacityM3(), BigDecimal.ZERO);
        store.update(details, actor);
        stores.flush();
        return DarkStoreResponse.from(store);
    }

    public DarkStoreResponse changeStatus(UUID id, long version, DarkStoreStatus status, UUID actor) {
        var store = current(id, version);
        if (status == DarkStoreStatus.ACTIVE) {
            requireActiveWarehouse(store.getReplenishmentWarehouseId());
        }
        var previous = store.getStatus();
        store.changeStatus(status, actor);
        stores.flush();
        return recordOperation(store, previous);
    }

    private DarkStore current(UUID id, long version) {
        var store = locations.lock(id);
        StoreLocations.requireVersion(store.getVersion(), version);
        return store;
    }

    private void requireActiveWarehouse(UUID id) {
        if (!warehouseEligibility.isActive(id)) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.REPLENISHMENT_WAREHOUSE_INACTIVE);
        }
    }

    private DarkStoreResponse recordOperation(DarkStore store, DarkStoreStatus previous) {
        history.save(new StoreOperationalHistory(store, previous));
        return DarkStoreResponse.from(store);
    }
}
