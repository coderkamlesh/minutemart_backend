package com.minutemart.quickcommerce.catalog.internal.exception;

import com.minutemart.quickcommerce.catalog.internal.enums.CatalogErrorCode;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import org.springframework.http.HttpStatus;

public class CatalogException extends BusinessException {

    public CatalogException(HttpStatus status, CatalogErrorCode code) {
        super(status, code);
    }

    public static CatalogException categoryNotFound() {
        return new CatalogException(HttpStatus.NOT_FOUND, CatalogErrorCode.CATEGORY_NOT_FOUND);
    }

    public static CatalogException parentCategoryNotFound() {
        return new CatalogException(HttpStatus.NOT_FOUND, CatalogErrorCode.PARENT_CATEGORY_NOT_FOUND);
    }

    public static CatalogException categorySlugExists() {
        return new CatalogException(HttpStatus.CONFLICT, CatalogErrorCode.CATEGORY_SLUG_EXISTS);
    }

    public static CatalogException categoryCycleDetected() {
        return new CatalogException(HttpStatus.BAD_REQUEST, CatalogErrorCode.CATEGORY_CYCLE_DETECTED);
    }

    public static CatalogException brandNotFound() {
        return new CatalogException(HttpStatus.NOT_FOUND, CatalogErrorCode.BRAND_NOT_FOUND);
    }

    public static CatalogException brandSlugExists() {
        return new CatalogException(HttpStatus.CONFLICT, CatalogErrorCode.BRAND_SLUG_EXISTS);
    }

    public static CatalogException productNotFound() {
        return new CatalogException(HttpStatus.NOT_FOUND, CatalogErrorCode.PRODUCT_NOT_FOUND);
    }

    public static CatalogException productSlugExists() {
        return new CatalogException(HttpStatus.CONFLICT, CatalogErrorCode.PRODUCT_SLUG_EXISTS);
    }

    public static CatalogException skuNotFound() {
        return new CatalogException(HttpStatus.NOT_FOUND, CatalogErrorCode.SKU_NOT_FOUND);
    }

    public static CatalogException skuCodeExists() {
        return new CatalogException(HttpStatus.CONFLICT, CatalogErrorCode.SKU_CODE_EXISTS);
    }

    public static CatalogException skuImageNotFound() {
        return new CatalogException(HttpStatus.NOT_FOUND, CatalogErrorCode.SKU_IMAGE_NOT_FOUND);
    }

    public static CatalogException skuBarcodeExists() {
        return new CatalogException(HttpStatus.CONFLICT, CatalogErrorCode.SKU_BARCODE_EXISTS);
    }

    public static CatalogException skuBarcodeNotFound() {
        return new CatalogException(HttpStatus.NOT_FOUND, CatalogErrorCode.SKU_BARCODE_NOT_FOUND);
    }

    public static CatalogException attributeDefinitionNotFound() {
        return new CatalogException(HttpStatus.NOT_FOUND, CatalogErrorCode.ATTRIBUTE_DEFINITION_NOT_FOUND);
    }

    public static CatalogException attributeDefinitionExists() {
        return new CatalogException(HttpStatus.CONFLICT, CatalogErrorCode.ATTRIBUTE_DEFINITION_EXISTS);
    }

    public static CatalogException attributeInUse() {
        return new CatalogException(HttpStatus.CONFLICT, CatalogErrorCode.ATTRIBUTE_IN_USE);
    }

    public static CatalogException attributeCategoryMismatch() {
        return new CatalogException(HttpStatus.BAD_REQUEST, CatalogErrorCode.ATTRIBUTE_CATEGORY_MISMATCH);
    }

    public static CatalogException invalidAttributeValue() {
        return new CatalogException(HttpStatus.BAD_REQUEST, CatalogErrorCode.INVALID_ATTRIBUTE_VALUE);
    }
}
