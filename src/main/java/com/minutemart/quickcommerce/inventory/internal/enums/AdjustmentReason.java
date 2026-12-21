package com.minutemart.quickcommerce.inventory.internal.enums;



public enum AdjustmentReason {
    DAMAGE,
    EXPIRY,
    WASTAGE,
    COUNT_VARIANCE,
    STOCK_CORRECTION;

    public MovementType movement(long delta) {
        if (delta == 0 || delta == Long.MIN_VALUE || (delta > 0 && this != COUNT_VARIANCE && this != STOCK_CORRECTION)) {
            throw new IllegalArgumentException("Invalid adjustment direction");
        }
        return switch (this) {
            case DAMAGE -> MovementType.DAMAGE_OUT;
            case EXPIRY -> MovementType.EXPIRY_OUT;
            case WASTAGE -> MovementType.WASTAGE_OUT;
            default -> delta > 0 ? MovementType.ADJUSTMENT_IN : MovementType.ADJUSTMENT_OUT;
        };
    }
}
