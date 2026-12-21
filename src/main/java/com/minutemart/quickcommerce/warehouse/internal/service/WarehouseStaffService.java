package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.identity.api.WarehouseStaffAccountApi;
import com.minutemart.quickcommerce.warehouse.events.WarehouseStaffChangedEvent;
import com.minutemart.quickcommerce.warehouse.internal.dto.AssignStaffRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.StaffPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.StaffResponse;
import com.minutemart.quickcommerce.warehouse.internal.entity.WarehouseStaff;
import com.minutemart.quickcommerce.warehouse.internal.entity.WarehouseStaffHistory;
import com.minutemart.quickcommerce.warehouse.internal.enums.StaffDesignation;
import com.minutemart.quickcommerce.warehouse.internal.enums.StaffStatus;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.WarehouseStaffHistoryRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.WarehouseStaffRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class WarehouseStaffService {
    private final StorageLocations locations;
    private final WarehouseStaffRepository staff;
    private final WarehouseStaffHistoryRepository history;
    private final WarehouseStaffAccountApi accounts;
    private final ApplicationEventPublisher events;

    public StaffResponse assign(UUID warehouseId, AssignStaffRequest request, UUID actor) {
        StorageLocations.requireActive(locations.lock(warehouseId).getStatus());
        requireEligible(request.accountId());
        if (staff.findByWarehouseIdAndAccountId(warehouseId, request.accountId()).isPresent()) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.STAFF_ALREADY_ASSIGNED);
        }
        return record(new WarehouseStaff(warehouseId, request.accountId(), request.designation(), actor));
    }

    @Transactional(readOnly = true)
    public StaffPage list(UUID warehouseId, StaffStatus status, StaffDesignation designation, int page, int size) {
        locations.find(warehouseId);
        var result = staff.list(warehouseId, status, designation, WarehousePaging.request(page, size));
        return new StaffPage(result.getContent().stream().map(StaffResponse::from).toList(),
                page, size, result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public StaffResponse get(UUID warehouseId, UUID id) {
        return StaffResponse.from(find(warehouseId, id));
    }

    public StaffResponse changeDesignation(UUID warehouseId, UUID id, long version,
            StaffDesignation designation, UUID actor) {
        StorageLocations.requireActive(locations.lock(warehouseId).getStatus());
        var assignment = current(warehouseId, id, version);
        requireEligible(assignment.getAccountId());
        assignment.changeDesignation(designation, actor);
        return record(assignment);
    }

    public StaffResponse changeStatus(UUID warehouseId, UUID id, long version, StaffStatus target, UUID actor) {
        var warehouse = locations.lock(warehouseId);
        var assignment = current(warehouseId, id, version);
        if (target == StaffStatus.ACTIVE) {
            StorageLocations.requireActive(warehouse.getStatus());
            requireEligible(assignment.getAccountId());
        }
        assignment.changeStatus(target, actor);
        return record(assignment);
    }

    private WarehouseStaff find(UUID warehouseId, UUID id) {
        return staff.findByIdAndWarehouseId(id, warehouseId).orElseThrow(() ->
                new WarehouseException(HttpStatus.NOT_FOUND, WarehouseErrorCode.STAFF_NOT_FOUND));
    }

    private WarehouseStaff current(UUID warehouseId, UUID id, long version) {
        var assignment = find(warehouseId, id);
        StorageLocations.requireVersion(assignment.getVersion(), version);
        return assignment;
    }

    private void requireEligible(UUID accountId) {
        if (!accounts.lockAndCheckActive(accountId)) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.STAFF_ACCOUNT_INELIGIBLE);
        }
    }

    private StaffResponse record(WarehouseStaff assignment) {
        var saved = staff.saveAndFlush(assignment);
        history.save(new WarehouseStaffHistory(saved));
        events.publishEvent(new WarehouseStaffChangedEvent(saved.getId(), saved.getAccountId(), saved.getVersion()));
        return StaffResponse.from(saved);
    }
}
