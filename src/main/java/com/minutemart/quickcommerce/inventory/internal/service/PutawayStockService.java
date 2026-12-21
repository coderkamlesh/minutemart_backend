package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.entity.Stock;
import com.minutemart.quickcommerce.inventory.internal.entity.StockMovement;
import com.minutemart.quickcommerce.inventory.internal.enums.MovementType;
import com.minutemart.quickcommerce.inventory.internal.enums.StockLocationType;
import com.minutemart.quickcommerce.inventory.internal.repository.InventoryBatchRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockMovementRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockRepository;
import com.minutemart.quickcommerce.warehouse.events.GoodsPutAwayEvent;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PutawayStockService {
    private final StockLocations locations;
    private final InventoryBatchRepository batches;
    private final StockRepository stocks;
    private final StockMovementRepository movements;

    @Transactional
    public void receive(GoodsPutAwayEvent event) {
        var stock = lockStock(event);
        // Check after locking: a concurrent delivery may have committed while we waited.
        var prior = movements.findByReferenceTypeAndReferenceId(
                MovementType.PUTAWAY.referenceType(), event.putawayItemId());
        if (prior.isPresent()) {
            var movement = prior.get();
            if (!movement.getStockId().equals(stock.getId()) || movement.getQuantity() != event.quantity()) {
                throw new IllegalStateException("Conflicting putaway item: " + event.putawayItemId());
            }
            return;
        }
        boolean expired = InventoryDates.expired(event.expiryDate(), InventoryDates.today());
        stock.receive(event.quantity(), expired);
        movements.saveAndFlush(new StockMovement(stock.getId(), MovementType.PUTAWAY, event.putawayItemId(),
                event.quantity(), event.performedBy(), event.occurredAt()));
    }

    private Stock lockStock(GoodsPutAwayEvent event) {
        var location = locations.resolve(StockLocationType.WAREHOUSE, event.warehouseId());
        batches.ensureBatch(UUID.randomUUID(), event.skuId(), event.sellerId(), event.batchNumber(),
                event.manufactureDate(), event.expiryDate(), event.unitCost(), event.currency(), event.packVolumeM3());
        var batch = batches.batchId(event.skuId(), event.sellerId(), event.batchNumber(), event.manufactureDate(),
                event.expiryDate(), event.unitCost(), event.currency(), event.packVolumeM3());
        stocks.ensureStock(UUID.randomUUID(), location, event.skuId(), batch, event.binId());
        return stocks.lock(location, batch, event.binId());
    }
}
