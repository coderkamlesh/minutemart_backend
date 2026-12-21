package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.dto.InspectionDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReceivingActor;
import com.minutemart.quickcommerce.warehouse.internal.dto.SubmitInspectionsRequest;
import com.minutemart.quickcommerce.warehouse.internal.entity.GoodsReceiptItem;
import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrderItem;
import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrderStatusHistory;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.GoodsReceiptItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.PurchaseOrderItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.PurchaseOrderRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.PurchaseOrderStatusHistoryRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.QualityInspectionRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class QualityInspectionService {
    private final WarehouseStaffAccess access;
    private final QualityInspectionQuery query;
    private final PurchaseOrderQuery purchases;
    private final GoodsReceiptItemRepository receiptItems;
    private final PurchaseOrderRepository orders;
    private final PurchaseOrderItemRepository orderItems;
    private final PurchaseOrderStatusHistoryRepository history;
    private final QualityInspectionRepository inspections;

    @Transactional
    public List<InspectionDetails> submit(UUID warehouseId, UUID receiptId, ReceivingActor actor,
            SubmitInspectionsRequest request) {
        // Serialize inspection, replacement and delivery decisions on the warehouse lock.
        access.requireInspector(warehouseId, actor);
        var receipt = query.findReceipt(warehouseId, receiptId);
        var order = purchases.find(warehouseId, receipt.getPurchaseOrderId());
        var previous = order.getStatus();
        var batches = receiptItems.findByGoodsReceiptIdOrderByLineNumberAsc(receiptId);
        var lines = orderItems.findByPurchaseOrderIdOrderByLineNumberAsc(order.getId());
        var now = Instant.now();
        var results = inspectBatches(batches, lines, request, actor.accountId(), now);

        receipt.updateInspectionStatus(batches);
        order.recordInspection(lines, actor.accountId(), now);
        if (order.getStatus() != previous) {
            orders.flush();
            history.save(new PurchaseOrderStatusHistory(order, previous, receipt.getGrnNumber()));
        }
        return results;
    }

    private List<InspectionDetails> inspectBatches(List<GoodsReceiptItem> batches, List<PurchaseOrderItem> lines,
            SubmitInspectionsRequest request, UUID inspector, Instant now) {
        var byBatch = batches.stream().collect(Collectors.toMap(GoodsReceiptItem::getId, Function.identity()));
        var byLine = lines.stream().collect(Collectors.toMap(PurchaseOrderItem::getId, Function.identity()));
        var results = new ArrayList<InspectionDetails>(request.lines().size());
        for (var line : request.lines()) {
            var batch = byBatch.get(line.goodsReceiptItemId());
            if (batch == null) {
                throw new WarehouseException(HttpStatus.BAD_REQUEST, WarehouseErrorCode.INSPECTION_ITEM_INVALID);
            }
            var item = byLine.get(batch.getPurchaseOrderItemId());
            if (item == null || !item.getSkuId().equals(batch.getSkuId())) {
                throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.INSPECTION_ITEM_INVALID);
            }
            var inspection = batch.inspect(line.acceptedQuantity(), line.rejectedQuantity(),
                    line.rejectionReason(), inspector, now);
            item.applyInspection(batch);
            results.add(InspectionDetails.from(inspections.save(inspection)));
        }
        return List.copyOf(results);
    }
}
