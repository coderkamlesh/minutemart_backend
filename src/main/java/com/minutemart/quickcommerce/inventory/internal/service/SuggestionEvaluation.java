package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.api.InventoryAvailabilityApi;
import com.minutemart.quickcommerce.inventory.internal.dto.Suggestion;
import com.minutemart.quickcommerce.store.api.StoreDemandApi;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SuggestionEvaluation {
    private final InventoryAvailabilityApi availability;
    private final StoreDemandApi stores;
    private final IncomingStock incoming;

    static long quantity(long reorder, long maximum, long free, long inbound) {
        if (maximum <= reorder || free > reorder || inbound > reorder - free) {
            return 0;
        }
        return maximum - free - inbound;
    }

    Map<UUID, Suggestion> evaluate(UUID store) {
        var suggestions = new HashMap<UUID, Suggestion>();
        var page = stores.supply(store, 0);
        var supply = incoming.calculate(store, page.demand());
        int offset = 0;
        while (true) {
            var ids = new HashSet<UUID>();
            page.levels().forEach(level -> ids.add(level.skuId()));
            var balances = availability.store(store, ids);
            for (var line : page.levels()) {
                var sku = line.skuId();
                long free = balances.get(sku).availableQuantity();
                long inbound = supply.incoming().getOrDefault(sku, 0L);
                long packs = quantity(line.reorderLevel(), line.maximumStockLevel(), free, inbound);
                if (packs > 0 && !supply.outstanding().contains(sku)) {
                    suggestions.put(sku, Suggestion.builder().warehouseId(page.warehouseId()).skuId(sku)
                            .reorderLevel(line.reorderLevel()).maximumStockLevel(line.maximumStockLevel())
                            .availableQuantity(free).incomingQuantity(inbound).suggestedQuantity(packs).status("OPEN").build());
                }
            }
            if (page.levels().size() < 500) {
                return suggestions;
            }
            offset += page.levels().size();
            page = stores.supply(store, offset);
        }
    }

    static boolean same(Suggestion saved, Suggestion current) {
        return current != null && saved.warehouseId().equals(current.warehouseId())
                && saved.reorderLevel() == current.reorderLevel() && saved.maximumStockLevel() == current.maximumStockLevel()
                && saved.availableQuantity() == current.availableQuantity() && saved.incomingQuantity() == current.incomingQuantity();
    }
}
