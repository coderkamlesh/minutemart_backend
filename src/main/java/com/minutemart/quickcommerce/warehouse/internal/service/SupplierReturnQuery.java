package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.dto.ReceivingActor;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReplacementDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReturnableBatch;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReturnablePage;
import com.minutemart.quickcommerce.warehouse.internal.dto.SupplierReturnChange;
import com.minutemart.quickcommerce.warehouse.internal.dto.SupplierReturnDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.SupplierReturnLine;
import com.minutemart.quickcommerce.warehouse.internal.dto.SupplierReturnPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.SupplierReturnSummary;
import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturn;
import com.minutemart.quickcommerce.warehouse.internal.enums.SupplierReturnAction;
import com.minutemart.quickcommerce.warehouse.internal.enums.SupplierReturnStatus;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.GoodsReceiptItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.SupplierReturnItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.SupplierReturnReplacementRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.SupplierReturnRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.SupplierReturnStatusHistoryRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class SupplierReturnQuery {
    private final WarehouseStaffAccess access;
    private final GoodsReceiptItemRepository batches;
    private final SupplierReturnRepository returns;
    private final SupplierReturnItemRepository items;
    private final SupplierReturnReplacementRepository replacements;
    private final SupplierReturnStatusHistoryRepository history;

    public ReturnablePage pending(UUID warehouseId, ReceivingActor actor, int page, int size) {
        access.requireReturnRead(warehouseId, actor);
        var result = batches.returnable(warehouseId, WarehousePaging.request(page, size));
        return new ReturnablePage(result.getContent().stream().map(ReturnableBatch::from).toList(),
                page, size, result.getTotalElements());
    }

    public SupplierReturnPage list(UUID warehouseId, ReceivingActor actor, SupplierReturnStatus status,
            UUID receiptId, int page, int size) {
        access.requireReturnRead(warehouseId, actor);
        var result = returns.list(warehouseId, status, receiptId, WarehousePaging.request(page, size));
        return new SupplierReturnPage(result.getContent().stream().map(SupplierReturnSummary::from).toList(),
                page, size, result.getTotalElements());
    }

    public SupplierReturnDetails details(UUID warehouseId, UUID id, ReceivingActor actor) {
        access.requireReturnRead(warehouseId, actor);
        return detailsOf(find(warehouseId, id));
    }

    public List<SupplierReturnChange> history(UUID warehouseId, UUID id, ReceivingActor actor) {
        access.requireReturnRead(warehouseId, actor);
        find(warehouseId, id);
        return changes(id);
    }

    private List<SupplierReturnChange> changes(UUID id) {
        return history.findBySupplierReturnIdOrderByReturnVersionDesc(id).stream()
                .map(SupplierReturnChange::from).toList();
    }

    SupplierReturnDetails detailsOf(SupplierReturn header) {
        var id = header.getId();
        var lines = items.findBySupplierReturnIdOrderByIdAsc(id).stream().map(SupplierReturnLine::from).toList();
        var links = replacements.links(id).stream().map(ReplacementDetails::from).toList();
        var credits = changes(id).stream().filter(row -> row.action() == SupplierReturnAction.CREDIT_RECORDED).toList();
        return new SupplierReturnDetails(SupplierReturnSummary.from(header), lines, links, credits);
    }

    SupplierReturn current(UUID warehouseId, UUID id, long version) {
        var header = find(warehouseId, id);
        StorageLocations.requireVersion(header.getVersion(), version);
        return header;
    }

    private SupplierReturn find(UUID warehouseId, UUID id) {
        return returns.findByIdAndWarehouseId(id, warehouseId).orElseThrow(() ->
                new WarehouseException(HttpStatus.NOT_FOUND, WarehouseErrorCode.RETURN_NOT_FOUND));
    }
}
