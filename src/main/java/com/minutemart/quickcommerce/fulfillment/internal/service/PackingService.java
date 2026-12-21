package com.minutemart.quickcommerce.fulfillment.internal.service;

import com.minutemart.quickcommerce.fulfillment.internal.dto.PackRequest;
import com.minutemart.quickcommerce.fulfillment.internal.dto.PackageDetails;
import com.minutemart.quickcommerce.fulfillment.internal.dto.PackageLine;
import com.minutemart.quickcommerce.fulfillment.internal.dto.PackageReceipt;
import com.minutemart.quickcommerce.fulfillment.internal.entity.ShipmentPackage;
import com.minutemart.quickcommerce.fulfillment.internal.entity.ShipmentPackageItem;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickError;
import com.minutemart.quickcommerce.fulfillment.internal.exception.PickException;
import com.minutemart.quickcommerce.fulfillment.internal.repository.PickProgressQuery;
import com.minutemart.quickcommerce.fulfillment.internal.repository.PickTaskRepository;
import com.minutemart.quickcommerce.fulfillment.internal.repository.ShipmentPackageItemRepository;
import com.minutemart.quickcommerce.fulfillment.internal.repository.ShipmentPackageRepository;
import com.minutemart.quickcommerce.store.api.StoreStockApi;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PackingService {
    private final StoreStockApi stores;
    private final PickTaskRepository tasks;
    private final PickProgressQuery scans;
    private final ShipmentPackageRepository packages;
    private final ShipmentPackageItemRepository items;
    private final ApplicationEventPublisher events;

    @Transactional
    public PackageReceipt pack(UUID storeId, UUID taskId, UUID actor, Set<String> roles, PackRequest request) {
        stores.requireKeeper(storeId, actor, roles);
        var task = tasks.findByIdAndStoreId(taskId, storeId)
                .orElseThrow(() -> new PickException(PickError.PICK_TASK_NOT_FOUND));
        task.requirePicker(actor);
        var existing = packages.findByTaskId(taskId);
        if (existing.isPresent()) {
            return existing.get().replay(actor, request);
        }

        var lines = scans.packageLines(taskId);
        long total = lines.stream().mapToLong(PackageLine::quantity).sum();
        if (total != scans.completedPacks(taskId)
                || lines.stream().map(PackageLine::allocationId).distinct().count() != lines.size()) {
            throw new PickException(PickError.PACKAGE_NOT_READY);
        }
        var shipment = new ShipmentPackage(task, actor, request, total);
        if (packages.existsByOperationIdOrPackageCode(request.operationId(), request.packageCode())) {
            throw new PickException(PickError.PACKAGE_CONFLICT);
        }
        try {
            packages.saveAndFlush(shipment);
        } catch (DataIntegrityViolationException collision) {
            // Different tasks can race for a globally unique label or operation ID.
            throw new PickException(PickError.PACKAGE_CONFLICT);
        }
        items.saveAll(lines.stream().map(line -> new ShipmentPackageItem(shipment.getId(), line)).toList());
        items.flush();
        events.publishEvent(shipment.readyEvent());
        return shipment.receipt();
    }

    @Transactional
    public PackageDetails details(UUID storeId, UUID packageId, UUID actor, Set<String> roles) {
        stores.requireRead(storeId, actor, roles);
        var shipment = packages.findByIdAndStoreId(packageId, storeId)
                .orElseThrow(() -> new PickException(PickError.PACKAGE_NOT_FOUND));
        var lines = items.findAllByPackageIdOrderByAllocationIdAsc(packageId)
                .stream().map(ShipmentPackageItem::line).toList();
        return new PackageDetails(shipment.receipt(), lines);
    }
}
