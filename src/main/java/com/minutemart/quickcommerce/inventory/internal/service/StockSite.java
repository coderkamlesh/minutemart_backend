package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.enums.StockLocationType;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import java.util.UUID;

public record StockSite(StockLocationType type, UUID id) {
    public static StockSite of(String scope, UUID id) {
        return new StockSite(switch (scope) {
            case "stores" -> StockLocationType.STORE;
            case "warehouses" -> StockLocationType.WAREHOUSE;
            default -> throw new TransferException(TransferError.STOCK_INVALID);
        }, id);
    }

    boolean store() {
        return type == StockLocationType.STORE;
    }
}
