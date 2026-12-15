package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentDetails;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentPage;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentSummary;
import com.minutemart.quickcommerce.store.internal.dto.ReviewReplenishmentRequest;
import com.minutemart.quickcommerce.store.internal.dto.StoreActor;
import com.minutemart.quickcommerce.store.internal.entity.ReplenishmentRequest;
import com.minutemart.quickcommerce.store.internal.entity.ReplenishmentRequestItem;
import com.minutemart.quickcommerce.store.internal.entity.ReplenishmentRequestStatusHistory;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentStatus;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import com.minutemart.quickcommerce.store.internal.repository.ReplenishmentRequestRepository;
import com.minutemart.quickcommerce.store.internal.repository.ReplenishmentRequestStatusHistoryRepository;
import com.minutemart.quickcommerce.warehouse.api.WarehouseManagerAccessApi;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class ReplenishmentReviewService {
    private final WarehouseManagerAccessApi access;
    private final StoreLocations locations;
    private final ReplenishmentRequestRepository requests;
    private final ReplenishmentRequestStatusHistoryRepository history;
    private final ReplenishmentLines lines;
    private final ReplenishmentHandover handover;

    public ReplenishmentPage pending(UUID warehouseId, StoreActor actor, int page, int size) {
        access.requireManager(warehouseId, actor.accountId(), actor.roles());
        var result = requests.queue(warehouseId, ReplenishmentStatus.SUBMITTED, DarkStorePaging.request(page, size));
        return new ReplenishmentPage(result.getContent().stream().map(ReplenishmentSummary::from).toList(),
                page, size, result.getTotalElements());
    }

    public ReplenishmentDetails get(UUID warehouseId, StoreActor actor, UUID id) {
        access.requireManager(warehouseId, actor.accountId(), actor.roles());
        var request = find(warehouseId, id);
        return ReplenishmentDetails.from(request, lines.load(id));
    }

    public ReplenishmentDetails review(UUID warehouseId, StoreActor actor, UUID id, long version,
            ReviewReplenishmentRequest input) {
        if (!actor.roles().contains(RoleName.WAREHOUSE_MANAGER.name())) {
            throw new DarkStoreException(HttpStatus.FORBIDDEN, DarkStoreErrorCode.STAFF_ACCESS_DENIED);
        }
        // Resolve only the immutable parent ID before locking. Cancellation locks the same store.
        var storeId = requests.submittedStoreId(warehouseId, id);
        storeId.ifPresent(locations::lock);
        access.requireManager(warehouseId, actor.accountId(), actor.roles());
        if (storeId.isEmpty()) {
            throw notFound();
        }
        var request = find(warehouseId, id);
        if (request.getVersion() != version) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.REPLENISHMENT_VERSION_CONFLICT);
        }
        request.requireSubmitted();
        var saved = lines.load(id);
        applyDecisions(saved, input.lines());
        request.completeReview(saved, actor.accountId(), input.reviewReason());
        requests.flush();
        history.save(new ReplenishmentRequestStatusHistory(request, ReplenishmentStatus.SUBMITTED,
                request.getReviewReason()));
        var details = ReplenishmentDetails.from(request, saved);
        handover.publish(details);
        return details;
    }

    private static void applyDecisions(List<ReplenishmentRequestItem> items,
            List<ReviewReplenishmentRequest.Decision> lines) {
        var decisions = new HashMap<UUID, ReviewReplenishmentRequest.Decision>();
        for (var line : lines) {
            if (decisions.put(line.requestItemId(), line) != null) {
                throw invalidLines();
            }
        }
        if (items.isEmpty() || items.size() != decisions.size()
                || items.stream().anyMatch(item -> !decisions.containsKey(item.getId()))) {
            throw invalidLines();
        }
        for (var item : items) {
            var decision = decisions.get(item.getId());
            item.decide(decision.approvedQuantity(), decision.decisionReason());
        }
    }

    private ReplenishmentRequest find(UUID warehouseId, UUID id) {
        return requests.findSubmitted(warehouseId, id).orElseThrow(ReplenishmentReviewService::notFound);
    }

    private static DarkStoreException notFound() {
        return new DarkStoreException(HttpStatus.NOT_FOUND, DarkStoreErrorCode.REPLENISHMENT_NOT_FOUND);
    }

    private static DarkStoreException invalidLines() {
        return new DarkStoreException(HttpStatus.BAD_REQUEST, DarkStoreErrorCode.REPLENISHMENT_REVIEW_LINES_INVALID);
    }
}
