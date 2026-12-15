package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.dto.GoodsReceiptLine;
import com.minutemart.quickcommerce.warehouse.internal.dto.GoodsReceiptPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.GoodsReceiptSummary;
import com.minutemart.quickcommerce.warehouse.internal.dto.InspectionDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.InspectionSummary;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReceivingActor;
import com.minutemart.quickcommerce.warehouse.internal.entity.GoodsReceipt;
import com.minutemart.quickcommerce.warehouse.internal.entity.QualityInspection;
import com.minutemart.quickcommerce.warehouse.internal.enums.GoodsReceiptStatus;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.GoodsReceiptItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.GoodsReceiptRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.QualityInspectionRepository;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class QualityInspectionQuery {
    private final WarehouseStaffAccess access;
    private final GoodsReceiptRepository receipts;
    private final GoodsReceiptItemRepository items;
    private final QualityInspectionRepository inspections;

    public GoodsReceiptPage pending(UUID warehouseId, ReceivingActor actor, int page, int size) {
        access.requireReceivingRead(warehouseId, actor);
        var result = receipts.pendingInspection(warehouseId, GoodsReceiptStatus.PENDING_INSPECTION,
                GoodsReceiptStatus.PARTIALLY_INSPECTED, WarehousePaging.request(page, size));
        return new GoodsReceiptPage(result.getContent().stream().map(GoodsReceiptSummary::from).toList(),
                page, size, result.getTotalElements());
    }

    public InspectionSummary summary(UUID warehouseId, UUID receiptId, ReceivingActor actor) {
        access.requireReceivingRead(warehouseId, actor);
        var receipt = findReceipt(warehouseId, receiptId);
        var decisions = inspections.history(receiptId).stream()
                .collect(Collectors.toMap(QualityInspection::getGoodsReceiptItemId, InspectionDetails::from));
        var batches = items.findByGoodsReceiptIdOrderByLineNumberAsc(receiptId).stream()
                .map(item -> new InspectionSummary.Batch(GoodsReceiptLine.from(item), decisions.get(item.getId())))
                .toList();
        return new InspectionSummary(GoodsReceiptSummary.from(receipt), batches);
    }

    public List<InspectionDetails> history(UUID warehouseId, UUID receiptId, ReceivingActor actor) {
        access.requireReceivingRead(warehouseId, actor);
        findReceipt(warehouseId, receiptId);
        return inspections.history(receiptId).stream().map(InspectionDetails::from).toList();
    }

    public InspectionDetails details(UUID warehouseId, UUID id, ReceivingActor actor) {
        access.requireReceivingRead(warehouseId, actor);
        return inspections.findInWarehouse(warehouseId, id).map(InspectionDetails::from)
                .orElseThrow(() -> new WarehouseException(HttpStatus.NOT_FOUND, WarehouseErrorCode.INSPECTION_NOT_FOUND));
    }

    GoodsReceipt findReceipt(UUID warehouseId, UUID receiptId) {
        return receipts.findByIdAndWarehouseId(receiptId, warehouseId).orElseThrow(() ->
                new WarehouseException(HttpStatus.NOT_FOUND, WarehouseErrorCode.RECEIPT_NOT_FOUND));
    }
}
