package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.store.internal.dto.AddAssortmentRequest;
import com.minutemart.quickcommerce.store.internal.dto.AssortmentPage;
import com.minutemart.quickcommerce.store.internal.dto.AssortmentResponse;
import com.minutemart.quickcommerce.store.internal.dto.StockLevels;
import com.minutemart.quickcommerce.store.internal.dto.StoreActor;
import com.minutemart.quickcommerce.store.internal.entity.StoreAssortment;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreErrorCode;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import com.minutemart.quickcommerce.store.internal.repository.StoreAssortmentRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class StoreAssortmentService {
    private final StoreStaffAccess access;
    private final AssortmentEligibility eligibility;
    private final StoreAssortmentRepository assortment;

    public AssortmentResponse add(UUID storeId, StoreActor actor, AddAssortmentRequest request) {
        var store = access.lockForManagement(storeId, actor);
        StoreLocations.requireActive(store.getStatus());
        if (assortment.findByStoreIdAndSkuId(storeId, request.skuId()).isPresent()) {
            throw new DarkStoreException(HttpStatus.CONFLICT, DarkStoreErrorCode.ASSORTMENT_EXISTS);
        }
        eligibility.requireListable(storeId, request.skuId());
        var item = new StoreAssortment(storeId, request.skuId(), request.levels(), actor.accountId());
        return AssortmentResponse.from(assortment.saveAndFlush(item));
    }

    public AssortmentPage list(UUID storeId, StoreActor actor, Boolean listed, int page, int size) {
        access.lockForManagement(storeId, actor);
        var result = assortment.list(storeId, listed, DarkStorePaging.request(page, size));
        return new AssortmentPage(result.getContent().stream().map(AssortmentResponse::from).toList(),
                page, size, result.getTotalElements());
    }

    public AssortmentResponse get(UUID storeId, StoreActor actor, UUID skuId) {
        access.lockForManagement(storeId, actor);
        return AssortmentResponse.from(find(storeId, skuId));
    }

    public AssortmentResponse update(UUID storeId, StoreActor actor, UUID skuId, long version, StockLevels levels) {
        var item = current(storeId, actor, skuId, version);
        item.updateLevels(levels, actor.accountId());
        assortment.flush();
        return AssortmentResponse.from(item);
    }

    public AssortmentResponse changeListing(UUID storeId, StoreActor actor, UUID skuId, long version, boolean listed) {
        var item = current(storeId, actor, skuId, version);
        if (listed) {
            eligibility.requireListable(storeId, skuId);
        }
        item.changeListing(listed, actor.accountId());
        assortment.flush();
        return AssortmentResponse.from(item);
    }

    private StoreAssortment current(UUID storeId, StoreActor actor, UUID skuId, long version) {
        access.lockForManagement(storeId, actor);
        var item = find(storeId, skuId);
        StoreLocations.requireVersion(item.getVersion(), version);
        return item;
    }

    private StoreAssortment find(UUID storeId, UUID skuId) {
        return assortment.findByStoreIdAndSkuId(storeId, skuId).orElseThrow(() ->
                new DarkStoreException(HttpStatus.NOT_FOUND, DarkStoreErrorCode.ASSORTMENT_NOT_FOUND));
    }
}
