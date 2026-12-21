package com.minutemart.quickcommerce.catalog.internal.enums;

import com.minutemart.quickcommerce.shared.response.ErrorCode;

public enum CatalogErrorCode implements ErrorCode {
    CATEGORY_NOT_FOUND("Category not found."),
    PARENT_CATEGORY_NOT_FOUND("Parent category not found."),
    CATEGORY_SLUG_EXISTS("A category with this slug already exists."),
    CATEGORY_CYCLE_DETECTED("Category cannot be assigned as its own parent or descendant."),
    BRAND_NOT_FOUND("Brand not found."),
    BRAND_SLUG_EXISTS("A brand with this slug already exists."),
    PRODUCT_NOT_FOUND("Product not found."),
    PRODUCT_SLUG_EXISTS("A product with this slug already exists."),
    SKU_NOT_FOUND("Product SKU not found."),
    SKU_CODE_EXISTS("A SKU with this code already exists."),
    SKU_IMAGE_NOT_FOUND("SKU image not found."),
    SKU_BARCODE_EXISTS("This barcode is already assigned to another SKU."),
    SKU_BARCODE_NOT_FOUND("SKU barcode not found."),
    ATTRIBUTE_DEFINITION_NOT_FOUND("Attribute definition not found."),
    ATTRIBUTE_DEFINITION_EXISTS("An attribute with this name already exists for the category."),
    ATTRIBUTE_IN_USE("Cannot delete an attribute definition that is assigned to one or more SKUs."),
    ATTRIBUTE_CATEGORY_MISMATCH("Attribute definition does not belong to the product's category."),
    INVALID_PACK_DIMENSIONS("Provide positive pack length, width and height together in centimetres."),
    INVALID_ATTRIBUTE_VALUE("Attribute value does not match the attribute definition's data type.");

    private final String message;

    CatalogErrorCode(String message) {
        this.message = message;
    }

    @Override
    public String message() {
        return message;
    }
}
