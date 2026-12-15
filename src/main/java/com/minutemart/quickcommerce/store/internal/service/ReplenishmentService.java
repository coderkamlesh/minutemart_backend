package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.store.internal.dto.CreateReplenishmentRequest;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentDetails;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentDraft;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentSummary;
import com.minutemart.quickcommerce.store.internal.dto.StoreActor;
import com.minutemart.quickcommerce.store.internal.entity.DarkStore;
import com.minutemart.quickcommerce.store.internal.entity.ReplenishmentRequest;
import com.minutemart.quickcommerce.store.internal.entity.ReplenishmentRequestStatusHistory;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentStatus;
import com.minutemart.quickcommerce.store.internal.enums.StaffDesignation;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import com.minutemart.quickcommerce.store.internal.repository.ReplenishmentRequestRepository;
import com.minutemart.quickcommerce.store.internal.repository.ReplenishmentRequestStatusHistoryRepository;
import com.minutemart.quickcommerce.warehouse.api.WarehouseEligibilityApi;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class ReplenishmentService {
    private final StoreStaffAccess access;
    private final WarehouseEligibilityApi warehouses;
    private final ReplenishmentRequestRepository requests;
    private final ReplenishmentRequestStatusHistoryRepository history;
    private final ReplenishmentQuery query;
    private final ReplenishmentLines lines;

    public record Creation(ReplenishmentDetails details, boolean created) {}

    public Creation create(UUID storeId, StoreActor actor, CreateReplenishmentRequest input) {
        if (input.idempotencyKey().startsWith("suggest:")) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.REPLENISHMENT_VERSION_CONFLICT);
        }
        return createDraft(storeId, actor, input);
    }

    Creation createDraft(UUID storeId, StoreActor actor, CreateReplenishmentRequest input) {
        var store = access.lockAssignment(storeId, actor.accountId(), actor.roles(), StaffDesignation.MANAGER);
        var existing = requests.findByStoreIdAndIdempotencyKey(storeId, input.idempotencyKey());
        var hash = ReplenishmentHash.of(input.draft());
        if (existing.isPresent()) {
            access.requireActiveAccount(actor.accountId());
            var saved = existing.get();
            saved.requireMatchingRequest(hash);
            return new Creation(ReplenishmentDetails.from(saved, lines.load(saved.getId())), false);
        }
        requireSource(store, actor);
        var request = requests.saveAndFlush(new ReplenishmentRequest(storeId, store.getReplenishmentWarehouseId(),
                input.idempotencyKey(), hash, input.draft().priority(), actor.accountId()));
        var saved = lines.write(request, input.draft(), false);
        history.save(new ReplenishmentRequestStatusHistory(request, null, null));
        return new Creation(ReplenishmentDetails.from(request, saved), true);
    }

    public ReplenishmentDetails replace(UUID storeId, StoreActor actor, UUID id, long version, ReplenishmentDraft draft) {
        var request = editable(storeId, actor, id, version);
        request.revise(draft.priority(), actor.accountId());
        var saved = lines.write(request, draft, true);
        requests.flush();
        return ReplenishmentDetails.from(request, saved);
    }

    public ReplenishmentDetails submit(UUID storeId, StoreActor actor, UUID id, long version) {
        var request = editable(storeId, actor, id, version);
        var saved = lines.requireSubmittable(request);
        request.submit(actor.accountId());
        recordChange(request, ReplenishmentStatus.DRAFT, null);
        return ReplenishmentDetails.from(request, saved);
    }

    public ReplenishmentSummary cancel(UUID storeId, StoreActor actor, UUID id, long version, String reason) {
        access.requireAssignment(storeId, actor.accountId(), actor.roles(), StaffDesignation.MANAGER);
        var request = current(storeId, id, version);
        var previous = request.getStatus();
        request.cancel(actor.accountId());
        recordChange(request, previous, reason.strip());
        return ReplenishmentSummary.from(request);
    }

    private ReplenishmentRequest editable(UUID storeId, StoreActor actor, UUID id, long version) {
        var store = access.lockAssignment(storeId, actor.accountId(), actor.roles(), StaffDesignation.MANAGER);
        requireSource(store, actor);
        var request = current(storeId, id, version);
        request.requireDraft();
        if (!request.getWarehouseId().equals(store.getReplenishmentWarehouseId())) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.REPLENISHMENT_SOURCE_CHANGED);
        }
        return request;
    }

    private void requireSource(DarkStore store, StoreActor actor) {
        // Warehouse operations lock the warehouse before the identity account. Keep that order here.
        boolean active = warehouses.isActive(store.getReplenishmentWarehouseId());
        access.requireActiveAccount(actor.accountId());
        if (!active) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.REPLENISHMENT_WAREHOUSE_INACTIVE);
        }
    }

    private ReplenishmentRequest current(UUID storeId, UUID id, long version) {
        var request = query.find(storeId, id);
        if (request.getVersion() != version) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.REPLENISHMENT_VERSION_CONFLICT);
        }
        return request;
    }

    private void recordChange(ReplenishmentRequest request, ReplenishmentStatus previous, String reason) {
        requests.flush();
        history.save(new ReplenishmentRequestStatusHistory(request, previous, reason));
    }
}
