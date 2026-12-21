package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentChange;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentDetails;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentPage;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentSummary;
import com.minutemart.quickcommerce.store.internal.dto.StoreActor;
import com.minutemart.quickcommerce.store.internal.entity.ReplenishmentRequest;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentStatus;
import com.minutemart.quickcommerce.store.internal.enums.StaffDesignation;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import com.minutemart.quickcommerce.store.internal.repository.ReplenishmentRequestRepository;
import com.minutemart.quickcommerce.store.internal.repository.ReplenishmentRequestStatusHistoryRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class ReplenishmentQuery {
    private final StoreStaffAccess access;
    private final ReplenishmentRequestRepository requests;
    private final ReplenishmentRequestStatusHistoryRepository history;
    private final ReplenishmentLines lines;

    public ReplenishmentPage list(UUID storeId, StoreActor actor, ReplenishmentStatus status, int page, int size) {
        authorize(storeId, actor);
        var result = requests.list(storeId, status, DarkStorePaging.request(page, size));
        return new ReplenishmentPage(result.getContent().stream().map(ReplenishmentSummary::from).toList(),
                page, size, result.getTotalElements());
    }

    public ReplenishmentDetails get(UUID storeId, StoreActor actor, UUID id) {
        authorize(storeId, actor);
        var request = find(storeId, id);
        return ReplenishmentDetails.from(request, lines.load(id));
    }

    public List<ReplenishmentChange> history(UUID storeId, StoreActor actor, UUID id) {
        authorize(storeId, actor);
        find(storeId, id);
        return history.findByRequestIdOrderByRequestVersionDesc(id).stream()
                .map(ReplenishmentChange::from).toList();
    }

    private void authorize(UUID storeId, StoreActor actor) {
        access.requireAssignment(storeId, actor.accountId(), actor.roles(), StaffDesignation.MANAGER);
    }

    ReplenishmentRequest find(UUID storeId, UUID id) {
        return requests.findByIdAndStoreId(id, storeId).orElseThrow(() ->
                new DarkStoreException(HttpStatus.NOT_FOUND, DarkStoreErrorCode.REPLENISHMENT_NOT_FOUND));
    }
}
