package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.catalog.api.CatalogSkuApi;
import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.warehouse.internal.entity.GoodsReceipt;
import com.minutemart.quickcommerce.warehouse.internal.entity.GoodsReceiptItem;
import com.minutemart.quickcommerce.warehouse.internal.entity.PurchaseOrderItem;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.GoodsReceiptItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.GoodsReceiptRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.PurchaseOrderItemRepository;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PutawayBatches {
    private final GoodsReceiptRepository receipts;
    private final GoodsReceiptItemRepository batches;
    private final PurchaseOrderItemRepository orderItems;
    private final CatalogSkuApi catalog;

    GoodsReceipt receipt(UUID warehouseId, UUID receiptId) {
        return receipts.findByIdAndWarehouseId(receiptId, warehouseId).orElseThrow(() ->
                new WarehouseException(HttpStatus.NOT_FOUND, WarehouseErrorCode.RECEIPT_NOT_FOUND));
    }

    Map<UUID, Batch> load(GoodsReceipt receipt) {
        var lines = orderItems.findByPurchaseOrderIdOrderByLineNumberAsc(receipt.getPurchaseOrderId()).stream()
                .collect(Collectors.toMap(PurchaseOrderItem::getId, Function.identity()));
        var missing = lines.values().stream().filter(line -> line.getPackLengthCm() == null)
                .map(PurchaseOrderItem::getSkuId).collect(Collectors.toSet());
        Map<UUID, SkuSnapshot> fallback = missing.isEmpty() ? Map.of() : catalog.findSkusByIds(missing);
        var result = new LinkedHashMap<UUID, Batch>();
        for (var item : batches.findByGoodsReceiptIdOrderByLineNumberAsc(receipt.getId())) {
            var line = lines.get(item.getPurchaseOrderItemId());
            if (line == null || !line.getSkuId().equals(item.getSkuId())) {
                throw invalid();
            }
            result.put(item.getId(), new Batch(item, line, fallback.get(item.getSkuId())));
        }
        return result;
    }

    static WarehouseException invalid() {
        return new WarehouseException(HttpStatus.BAD_REQUEST, WarehouseErrorCode.PUTAWAY_BATCH_INVALID);
    }

    record Batch(GoodsReceiptItem item, PurchaseOrderItem orderLine, SkuSnapshot fallback) {
        BigDecimal volume() {
            if (orderLine.getPackLengthCm() != null) {
                return cubicMetres(orderLine.getPackLengthCm(), orderLine.getPackWidthCm(), orderLine.getPackHeightCm());
            }
            return fallback == null ? null
                    : cubicMetres(fallback.packLengthCm(), fallback.packWidthCm(), fallback.packHeightCm());
        }

        private static BigDecimal cubicMetres(BigDecimal length, BigDecimal width, BigDecimal height) {
            if (length == null || width == null || height == null) {
                return null;
            }
            return length.multiply(width).multiply(height).movePointLeft(6);
        }

        BigDecimal requireVolume() {
            var volume = volume();
            if (volume == null || volume.signum() <= 0) {
                throw new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.PUTAWAY_DIMENSIONS_REQUIRED);
            }
            return volume;
        }

        BigDecimal captureVolume() {
            var volume = requireVolume();
            if (orderLine.getPackLengthCm() == null) {
                orderLine.captureMissingDimensions(fallback.packLengthCm(), fallback.packWidthCm(), fallback.packHeightCm());
            }
            return volume;
        }
    }
}
