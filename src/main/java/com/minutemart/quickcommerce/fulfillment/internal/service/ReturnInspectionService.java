package com.minutemart.quickcommerce.fulfillment.internal.service;

import com.minutemart.quickcommerce.fulfillment.internal.dto.ReturnInspectionReceipt;
import com.minutemart.quickcommerce.fulfillment.internal.dto.ReturnInspectionRequest;
import com.minutemart.quickcommerce.fulfillment.internal.entity.PackageReturnItem;
import com.minutemart.quickcommerce.fulfillment.internal.entity.ShipmentPackageItem;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickError;
import com.minutemart.quickcommerce.fulfillment.internal.enums.ReturnOutcome;
import com.minutemart.quickcommerce.fulfillment.internal.exception.PickException;
import com.minutemart.quickcommerce.fulfillment.internal.repository.PackageReturnItemRepository;
import com.minutemart.quickcommerce.fulfillment.internal.repository.PackageReturnRepository;
import com.minutemart.quickcommerce.fulfillment.internal.repository.ShipmentPackageItemRepository;
import com.minutemart.quickcommerce.fulfillment.internal.repository.ShipmentPackageRepository;
import com.minutemart.quickcommerce.inventory.api.ReturnStockApi;
import com.minutemart.quickcommerce.order.api.OrderReturnApi;
import com.minutemart.quickcommerce.store.api.StoreStockApi;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReturnInspectionService {
    private final StoreStockApi stores;
    private final ShipmentPackageRepository packages;
    private final PackageReturnRepository returns;
    private final ShipmentPackageItemRepository packageItems;
    private final PackageReturnItemRepository returnItems;
    private final ReturnStockApi stock;
    private final OrderReturnApi orders;

    @Transactional
    public ReturnInspectionReceipt inspect(UUID storeId, UUID packageId, UUID actor, Set<String> roles,
                                           ReturnInspectionRequest request) {
        boolean missing = request.lines().stream()
                .anyMatch(line -> line.outcome() == ReturnOutcome.MISSING);
        if (missing) {
            stores.requireManager(storeId, actor, roles);
        } else {
            stores.requireKeeper(storeId, actor, roles);
        }
        packages.findByIdAndStoreId(packageId, storeId)
                .orElseThrow(() -> new PickException(PickError.PACKAGE_NOT_FOUND));
        var row = returns.lockByPackageId(packageId)
                .orElseThrow(() -> new PickException(PickError.PACKAGE_NOT_FOUND));
        if (row.inspected()) {
            if (!row.inspectionMatches(request.operationId())) {
                throw new PickException(PickError.PACKAGE_RETURN_CONFLICT);
            }
            return row.inspectionReceipt(returnItems.findAllByPackageIdOrderByCreatedAtAscIdAsc(packageId)
                    .stream().map(PackageReturnItem::receipt).toList());
        }
        var byId = new HashMap<UUID, ShipmentPackageItem>();
        packageItems.findAllByPackageIdOrderByAllocationIdAsc(packageId)
                .forEach(item -> byId.put(item.getId(), item));
        var decided = new HashMap<UUID, Long>();
        for (var line : request.lines()) {
            if (!byId.containsKey(line.packageItemId())
                    || (line.outcome() == ReturnOutcome.SALEABLE) != (line.binId() != null)) {
                throw new PickException(PickError.PACKAGE_RETURN_CONFLICT);
            }
            decided.merge(line.packageItemId(), line.quantity(), Math::addExact);
        }
        if (decided.size() != byId.size() || byId.entrySet().stream()
                .anyMatch(entry -> !Long.valueOf(entry.getValue().getQuantity()).equals(decided.get(entry.getKey())))) {
            throw new PickException(PickError.PACKAGE_RETURN_CONFLICT);
        }
        var now = Instant.now();
        var saved = new ArrayList<ReturnInspectionReceipt.Line>();
        for (var line : request.lines()) {
            var item = byId.get(line.packageItemId());
            var decision = returnItems.save(new PackageReturnItem(packageId, item, line.outcome(),
                    line.binId(), line.quantity(), now));
            if (line.outcome() == ReturnOutcome.SALEABLE) {
                var result = stock.restock(new ReturnStockApi.Command(storeId, decision.id(), item.getSkuId(),
                        item.getBatchId(), line.binId(), line.quantity(), actor, roles));
                if (result != ReturnStockApi.Result.RESTOCKED) {
                    throw new PickException(PickError.RETURN_STOCK_REJECTED);
                }
            }
            saved.add(decision.receipt());
        }
        row.inspect(request.operationId(), actor, now);
        orders.recordReturn(row.receipt().orderId(), packageId);
        return row.inspectionReceipt(saved);
    }
}
