package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.seller.api.SellerProcurementApi;
import com.minutemart.quickcommerce.warehouse.internal.dto.CreatePurchaseOrderRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.PurchaseOrderDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.PurchaseOrderSummary;
import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrder;
import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrderItem;
import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrderStatusHistory;
import com.minutemart.quickcommerce.warehouse.internal.enums.PurchaseOrderStatus;
import com.minutemart.quickcommerce.warehouse.internal.repository.PurchaseOrderItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.PurchaseOrderRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.PurchaseOrderStatusHistoryRepository;
import java.util.ArrayList;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class PurchaseOrderService {
    private final StorageLocations locations;
    private final SellerProcurementApi procurement;
    private final PurchaseOrderRepository orders;
    private final PurchaseOrderItemRepository items;
    private final PurchaseOrderStatusHistoryRepository history;
    private final PurchaseOrderQuery query;
    private final PurchaseOrderResumePolicy resumePolicy;

    public record IssueResult(PurchaseOrderDetails details, boolean created) {}

    public IssueResult issue(UUID warehouseId, CreatePurchaseOrderRequest request, UUID actor) {
        var hash = PurchaseRequestHash.of(request);
        var warehouse = locations.lock(warehouseId);
        var existing = orders.findByWarehouseIdAndIdempotencyKey(warehouseId, request.idempotencyKey());
        if (existing.isPresent()) {
            var order = existing.get();
            order.requireMatchingRequest(hash);
            return new IssueResult(query.details(warehouseId, order.getId()), false);
        }

        StorageLocations.requireActive(warehouse.getStatus());
        var snapshot = procurement.preparePurchase(request.toCommand());
        var order = orders.saveAndFlush(new PurchaseOrder(warehouseId, request.idempotencyKey(), hash,
                request.expectedDeliveryAt(), snapshot, actor));
        var lines = new ArrayList<PurchaseOrderItem>(snapshot.items().size());
        for (var item : snapshot.items()) {
            lines.add(items.save(new PurchaseOrderItem(order.getId(), lines.size() + 1, item)));
        }
        history.save(new PurchaseOrderStatusHistory(order, null, null));
        return new IssueResult(PurchaseOrderDetails.from(order, lines), true);
    }

    public PurchaseOrderSummary changeStatus(UUID warehouseId, UUID id, long version,
            PurchaseOrderStatus target, String reason, UUID actor) {
        var warehouse = locations.lock(warehouseId);
        var order = query.find(warehouseId, id);
        StorageLocations.requireVersion(order.getVersion(), version);
        var previous = order.getStatus();
        if (target == PurchaseOrderStatus.ISSUED) {
            order.requireTransition(target);
            StorageLocations.requireActive(warehouse.getStatus());
            resumePolicy.requireEligible(order);
        }
        order.changeStatus(target, reason, actor);
        orders.flush();
        history.save(new PurchaseOrderStatusHistory(order, previous, reason));
        return PurchaseOrderSummary.from(order);
    }
}
