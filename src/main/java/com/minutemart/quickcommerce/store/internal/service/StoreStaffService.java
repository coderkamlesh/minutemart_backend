package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.identity.api.StoreStaffAccountApi;
import com.minutemart.quickcommerce.store.events.StoreStaffChangedEvent;
import com.minutemart.quickcommerce.store.internal.dto.AssignStaffRequest;
import com.minutemart.quickcommerce.store.internal.dto.StaffPage;
import com.minutemart.quickcommerce.store.internal.dto.StaffResponse;
import com.minutemart.quickcommerce.store.internal.entity.StoreStaff;
import com.minutemart.quickcommerce.store.internal.entity.StoreStaffHistory;
import com.minutemart.quickcommerce.store.internal.enums.StaffDesignation;
import com.minutemart.quickcommerce.store.internal.enums.StaffStatus;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import com.minutemart.quickcommerce.store.internal.repository.StoreStaffHistoryRepository;
import com.minutemart.quickcommerce.store.internal.repository.StoreStaffRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class StoreStaffService {
    private final StoreLocations locations;
    private final StoreStaffRepository staff;
    private final StoreStaffHistoryRepository history;
    private final StoreStaffAccountApi accounts;
    private final ApplicationEventPublisher events;

    public StaffResponse assign(UUID storeId, AssignStaffRequest request, UUID actor) {
        StoreLocations.requireActive(locations.lock(storeId).getStatus());
        requireEligible(request.accountId());
        if (staff.findByStoreIdAndAccountId(storeId, request.accountId()).isPresent()) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.STAFF_ALREADY_ASSIGNED);
        }
        return record(new StoreStaff(storeId, request.accountId(), request.designation(), actor));
    }

    @Transactional(readOnly = true)
    public StaffPage list(UUID storeId, StaffStatus status, StaffDesignation designation, int page, int size) {
        locations.find(storeId);
        var result = staff.list(storeId, status, designation, DarkStorePaging.request(page, size));
        return new StaffPage(result.getContent().stream().map(StaffResponse::from).toList(),
                page, size, result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public StaffResponse get(UUID storeId, UUID id) {
        return StaffResponse.from(find(storeId, id));
    }

    public StaffResponse changeDesignation(UUID storeId, UUID id, long version,
            StaffDesignation designation, UUID actor) {
        StoreLocations.requireActive(locations.lock(storeId).getStatus());
        var assignment = current(storeId, id, version);
        requireEligible(assignment.getAccountId());
        assignment.changeDesignation(designation, actor);
        return record(assignment);
    }

    public StaffResponse changeStatus(UUID storeId, UUID id, long version, StaffStatus target, UUID actor) {
        var store = locations.lock(storeId);
        var assignment = current(storeId, id, version);
        if (target == StaffStatus.ACTIVE) {
            StoreLocations.requireActive(store.getStatus());
            requireEligible(assignment.getAccountId());
        }
        assignment.changeStatus(target, actor);
        return record(assignment);
    }

    private StoreStaff find(UUID storeId, UUID id) {
        return staff.findByIdAndStoreId(id, storeId).orElseThrow(() ->
                new DarkStoreException(HttpStatus.NOT_FOUND, DarkStoreErrorCode.STAFF_NOT_FOUND));
    }

    private StoreStaff current(UUID storeId, UUID id, long version) {
        var assignment = find(storeId, id);
        StoreLocations.requireVersion(assignment.getVersion(), version);
        return assignment;
    }

    private void requireEligible(UUID accountId) {
        if (!accounts.lockAndCheckActive(accountId)) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.STAFF_ACCOUNT_INELIGIBLE);
        }
    }

    private StaffResponse record(StoreStaff assignment) {
        var saved = staff.saveAndFlush(assignment);
        history.save(new StoreStaffHistory(saved));
        events.publishEvent(new StoreStaffChangedEvent(saved.getId(), saved.getAccountId(), saved.getVersion()));
        return StaffResponse.from(saved);
    }
}
