package com.minutemart.quickcommerce.inventory.api;

import java.util.Set;
import java.util.UUID;

/** Restocks inspected returned packs into an active store bin. */
public interface ReturnStockApi {
    record Command(UUID storeId, UUID referenceId, UUID skuId, UUID batchId, UUID binId,
                   long quantity, UUID actorId, Set<String> roles) {}

    enum Result { RESTOCKED, REJECTED }

    /** Replaying a committed reference is safe and does not restock twice. */
    Result restock(Command command);
}
