package com.minutemart.quickcommerce.inventory.internal.enums;

public enum MovementType {
    ADJUSTMENT_IN(MovementReferenceType.STOCK_ADJUSTMENT),
    ADJUSTMENT_OUT(MovementReferenceType.STOCK_ADJUSTMENT),
    DAMAGE_OUT(MovementReferenceType.STOCK_ADJUSTMENT),
    EXPIRY_OUT(MovementReferenceType.STOCK_ADJUSTMENT),
    WASTAGE_OUT(MovementReferenceType.STOCK_ADJUSTMENT),
    PUTAWAY(MovementReferenceType.PUTAWAY_ITEM),
    ORDER_OUT(MovementReferenceType.ORDER_ALLOCATION),
    TRANSFER_OUT(MovementReferenceType.TRANSFER_DISPATCH_ITEM),
    TRANSFER_IN(MovementReferenceType.TRANSFER_RECEIPT_ITEM),
    RETURN_IN(MovementReferenceType.PACKAGE_RETURN_ITEM);

    private final MovementReferenceType referenceType;

    MovementType(MovementReferenceType referenceType) {
        this.referenceType = referenceType;
    }

    public MovementReferenceType referenceType() {
        return referenceType;
    }
}
