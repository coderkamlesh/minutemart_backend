package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.api.ReturnStockApi;
import com.minutemart.quickcommerce.inventory.internal.entity.StockMovement;
import com.minutemart.quickcommerce.inventory.internal.enums.MovementReferenceType;
import com.minutemart.quickcommerce.inventory.internal.enums.MovementType;
import com.minutemart.quickcommerce.inventory.internal.enums.StockLocationType;
import com.minutemart.quickcommerce.inventory.internal.repository.InventoryBatchRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockMovementRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockRepository;
import com.minutemart.quickcommerce.store.api.StoreStockApi;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ReturnStockService implements ReturnStockApi {
    private final StockLocations locations;
    private final StockRepository stocks;
    private final StockMovementRepository movements;
    private final InventoryBatchRepository batches;
    private final StoreStockApi stores;

    @Override
    @Transactional
    public Result restock(Command command) {
        if (command.quantity() <= 0) {
            return Result.REJECTED;
        }
        stores.requireRead(command.storeId(), command.actorId(), command.roles());
        var existing = movements.findByReferenceTypeAndReferenceId(
                MovementReferenceType.PACKAGE_RETURN_ITEM, command.referenceId());
        if (existing.isPresent()) {
            return Result.RESTOCKED;
        }
        var batch = batches.findById(command.batchId()).orElse(null);
        if (batch == null || InventoryDates.expired(batch.getExpiryDate(), InventoryDates.today())) {
            return Result.REJECTED;
        }
        var location = locations.resolve(StockLocationType.STORE, command.storeId());
        stocks.ensureStock(UUID.randomUUID(), location, command.skuId(), command.batchId(), command.binId());
        var stock = stocks.lock(location, command.batchId(), command.binId());
        if (stock == null) {
            return Result.REJECTED;
        }
        stock.receive(command.quantity(), false);
        movements.save(new StockMovement(stock.getId(), MovementType.RETURN_IN, command.referenceId(),
                command.quantity(), command.actorId(), Instant.now()));
        stocks.flush();
        stores.adjust(command.storeId(), command.binId(), null,
                batch.getPackVolumeM3().multiply(BigDecimal.valueOf(command.quantity())), command.actorId());
        return Result.RESTOCKED;
    }
}
