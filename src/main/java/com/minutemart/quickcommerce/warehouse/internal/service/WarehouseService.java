package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.dto.CreateWarehouseRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.WarehouseDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.WarehousePage;
import com.minutemart.quickcommerce.warehouse.internal.dto.WarehouseResponse;
import com.minutemart.quickcommerce.warehouse.internal.entity.Warehouse;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseStatus;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.WarehouseRepository;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class WarehouseService {
    private final WarehouseRepository warehouses;
    private final StorageLocations locations;
    private final WarehouseCapacity capacity;

    public WarehouseResponse create(CreateWarehouseRequest request, UUID actor) {
        var warehouse = new Warehouse(request.normalizedCode(), request.details(), actor);
        try {
            return WarehouseResponse.from(warehouses.saveAndFlush(warehouse));
        } catch (DataIntegrityViolationException ex) {
            if (ex.getMostSpecificCause() instanceof SQLException sql && "23505".equals(sql.getSQLState())
                    && sql.getMessage().contains("uq_warehouse_code")) {
                throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.WAREHOUSE_CODE_EXISTS);
            }
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public WarehousePage list(WarehouseStatus status, int page, int size) {
        var result = warehouses.list(status, WarehousePaging.request(page, size));
        return new WarehousePage(result.getContent().stream().map(WarehouseResponse::from).toList(),
                page, size, result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public WarehouseResponse get(UUID id) {
        return WarehouseResponse.from(locations.find(id));
    }

    public WarehouseResponse update(UUID id, long version, WarehouseDetails details, UUID actor) {
        var warehouse = current(id, version);
        capacity.requireSpace(id, details.storageCapacityM3(), BigDecimal.ZERO);
        warehouse.update(details, actor);
        return flush(warehouse);
    }

    public WarehouseResponse changeStatus(UUID id, long version, WarehouseStatus status, UUID actor) {
        var warehouse = current(id, version);
        warehouse.changeStatus(status, actor);
        return flush(warehouse);
    }

    private Warehouse current(UUID id, long version) {
        var warehouse = locations.lock(id);
        StorageLocations.requireVersion(warehouse.getVersion(), version);
        return warehouse;
    }

    private WarehouseResponse flush(Warehouse warehouse) {
        try {
            warehouses.flush();
        } catch (OptimisticLockingFailureException ex) {
            throw versionConflict();
        }
        return WarehouseResponse.from(warehouse);
    }

    private static WarehouseException versionConflict() {
        return new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.WAREHOUSE_VERSION_CONFLICT);
    }
}
