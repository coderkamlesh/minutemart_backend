package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentDraft;
import com.minutemart.quickcommerce.store.internal.entity.ReplenishmentRequest;
import com.minutemart.quickcommerce.store.internal.entity.ReplenishmentRequestItem;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import com.minutemart.quickcommerce.store.internal.repository.ReplenishmentRequestItemRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ReplenishmentLines {
    private final AssortmentEligibility eligibility;
    private final ReplenishmentRequestItemRepository items;

    List<ReplenishmentRequestItem> load(UUID id) {
        return items.findByRequestIdOrderByLineNumberAsc(id);
    }

    List<ReplenishmentRequestItem> write(ReplenishmentRequest request, ReplenishmentDraft draft, boolean replace) {
        var ids = new HashSet<UUID>();
        for (var line : draft.lines()) {
            if (!ids.add(line.skuId())) {
                throw new DarkStoreException(HttpStatus.BAD_REQUEST, DarkStoreErrorCode.REPLENISHMENT_DUPLICATE_SKU);
            }
        }
        var snapshots = requireEligible(request.getStoreId(), ids);
        if (replace) {
            // Release both unique keys before inserting the replacement draft in its new order.
            load(request.getId()).forEach(items::delete);
            items.flush();
        }
        var saved = new ArrayList<ReplenishmentRequestItem>(ids.size());
        for (var line : draft.lines()) {
            saved.add(items.save(new ReplenishmentRequestItem(request.getId(), saved.size() + 1,
                    snapshots.get(line.skuId()), line.requestedQuantity())));
        }
        return saved;
    }

    List<ReplenishmentRequestItem> requireSubmittable(ReplenishmentRequest request) {
        var saved = load(request.getId());
        var ids = new HashSet<UUID>();
        saved.forEach(line -> ids.add(line.getSkuId()));
        var current = requireEligible(request.getStoreId(), ids);
        for (var line : saved) {
            if (line.getStorageType() != current.get(line.getSkuId()).storageType()) {
                throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.REPLENISHMENT_STORAGE_CHANGED);
            }
        }
        return saved;
    }

    private Map<UUID, SkuSnapshot> requireEligible(UUID storeId, Set<UUID> ids) {
        var current = eligibility.eligibleSnapshots(storeId, ids);
        if (ids.isEmpty() || !current.keySet().containsAll(ids)) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.REPLENISHMENT_SKU_INELIGIBLE);
        }
        return current;
    }
}
