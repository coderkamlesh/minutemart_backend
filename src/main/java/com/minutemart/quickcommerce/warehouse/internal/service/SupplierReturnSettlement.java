package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.dto.LinkReplacementRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReceivingActor;
import com.minutemart.quickcommerce.warehouse.internal.dto.RecordCreditNoteRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.SupplierReturnSummary;
import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturn;
import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturnItem;
import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturnStatusHistory;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.SupplierReturnItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.SupplierReturnRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.SupplierReturnStatusHistoryRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class SupplierReturnSettlement {
    private final WarehouseStaffAccess access;
    private final SupplierReturnQuery query;
    private final SupplierReturnRepository returns;
    private final SupplierReturnItemRepository items;
    private final SupplierReturnStatusHistoryRepository history;
    private final ReturnReplacementLinker replacementLinker;
    private final PurchaseOrderCredit orderCredit;

    public SupplierReturnSummary replace(UUID warehouseId, UUID id, long version, ReceivingActor actor,
            LinkReplacementRequest request) {
        access.requireManager(warehouseId, actor);
        var header = query.current(warehouseId, id, version);
        header.requireDispatched();
        var lines = items.findBySupplierReturnIdOrderByIdAsc(id);
        var line = select(lines, request.supplierReturnItemId());
        replacementLinker.link(header, line, request, actor.accountId());
        header.recordSettlement(lines, actor.accountId());
        return recordSettlement(header, line.getId(), request.quantity(), null, null);
    }

    public SupplierReturnSummary credit(UUID warehouseId, UUID id, long version, ReceivingActor actor,
            RecordCreditNoteRequest request) {
        access.requireCreditAdmin(warehouseId, actor);
        var header = query.current(warehouseId, id, version);
        header.requireDispatched();
        var lines = items.findBySupplierReturnIdOrderByIdAsc(id);
        var line = select(lines, request.supplierReturnItemId());
        var reference = request.reference();
        if (history.existsBySupplierReturnItemIdAndCreditNoteReference(line.getId(), reference)) {
            throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.RETURN_CREDIT_DUPLICATE);
        }
        line.credit(request.quantity());
        orderCredit.apply(header, line, request, actor.accountId());
        header.recordSettlement(lines, actor.accountId());
        return recordSettlement(header, line.getId(), request.quantity(), reference, request.amount());
    }

    private SupplierReturnItem select(List<SupplierReturnItem> lines, UUID id) {
        return lines.stream().filter(line -> line.getId().equals(id)).findFirst().orElseThrow(() ->
                new WarehouseException(HttpStatus.BAD_REQUEST, WarehouseErrorCode.RETURN_ITEM_INVALID));
    }

    private SupplierReturnSummary recordSettlement(SupplierReturn header, UUID itemId, int quantity,
            String reference, BigDecimal amount) {
        returns.flush();
        history.save(SupplierReturnStatusHistory.settlement(header, itemId, quantity, reference, amount));
        return SupplierReturnSummary.from(header);
    }
}
