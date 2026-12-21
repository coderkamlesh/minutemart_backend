package com.minutemart.quickcommerce.catalog.internal.dto;

import com.minutemart.quickcommerce.catalog.internal.entity.SkuBarcode;
import com.minutemart.quickcommerce.catalog.internal.enums.BarcodeType;
import java.time.Instant;
import java.util.UUID;

public record SkuBarcodeResponse(
        UUID id,
        String barcode,
        BarcodeType barcodeType,
        Instant createdAt) {

    public static SkuBarcodeResponse from(SkuBarcode skuBarcode) {
        return new SkuBarcodeResponse(
                skuBarcode.getId(),
                skuBarcode.getBarcode(),
                skuBarcode.getBarcodeType(),
                skuBarcode.getCreatedAt());
    }
}
