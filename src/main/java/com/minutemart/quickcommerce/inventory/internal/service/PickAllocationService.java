package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.api.PickAllocationApi;
import com.minutemart.quickcommerce.inventory.internal.repository.PickAllocationQuery.Row;
import com.minutemart.quickcommerce.inventory.internal.repository.PickAllocationQuery;
import com.minutemart.quickcommerce.store.api.StoreStockApi;
import com.minutemart.quickcommerce.store.api.StoreTransferApi;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PickAllocationService implements PickAllocationApi {
    private final PickAllocationQuery query;
    private final StoreTransferApi stores;
    private final StoreStockApi storage;

    @Override
    @Transactional
    public List<Allocation> confirmed(UUID storeId, UUID orderId, UUID reservationId) {
        var rows = query.confirmed(storeId, orderId, reservationId);
        if (rows.isEmpty()) {
            return List.of();
        }
        var types = stores.eligibleStorage(storeId, rows.stream().map(Row::skuId).collect(Collectors.toSet()));
        var activeBins = new HashMap<String, Set<UUID>>();
        var today = InventoryDates.today();
        return rows.stream().map(row -> {
            String type = types.get(row.skuId());
            boolean eligible = row.usable() && !InventoryDates.expired(row.expiryDate(), today)
                    && type != null && activeBins.computeIfAbsent(type, key -> storage.bins(storeId, key)
                            .stream().map(StoreStockApi.Bin::id).collect(Collectors.toSet())).contains(row.binId());
            return new Allocation(row.allocationId(), row.skuId(), row.batchId(), row.batchNumber(),
                    row.binId(), row.reservedPacks(), row.expiryDate(), eligible);
        }).toList();
    }
}
