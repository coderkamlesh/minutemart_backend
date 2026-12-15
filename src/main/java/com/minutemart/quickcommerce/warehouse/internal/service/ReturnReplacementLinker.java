package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.dto.LinkReplacementRequest;
import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturn;
import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturnItem;
import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturnReplacement;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.GoodsReceiptItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.GoodsReceiptRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.SupplierReturnReplacementRepository;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ReturnReplacementLinker {
    private final GoodsReceiptItemRepository batches;
    private final GoodsReceiptRepository receipts;
    private final SupplierReturnReplacementRepository replacements;

    void link(SupplierReturn header, SupplierReturnItem line, LinkReplacementRequest request, UUID actor) {
        var batch = batches.findById(request.replacementReceiptItemId()).orElseThrow(this::invalidReplacement);
        var receipt = receipts.findByIdAndWarehouseId(batch.getGoodsReceiptId(), header.getWarehouseId())
                .orElseThrow(this::invalidReplacement);
        if (!receipt.getPurchaseOrderId().equals(header.getPurchaseOrderId())
                || !receipt.getReceivedAt().isAfter(header.getDispatchedAt())
                || replacements.existsBySupplierReturnItemIdAndReplacementReceiptItemId(line.getId(), batch.getId())) {
            throw invalidReplacement();
        }

        // GRN and QC already counted these packs. Linking only consumes the replacement balance.
        line.replace(batch, request.quantity());
        replacements.save(new SupplierReturnReplacement(line.getId(), batch.getId(), request.quantity(), actor));
    }

    private WarehouseException invalidReplacement() {
        return new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.RETURN_REPLACEMENT_INVALID);
    }
}
