package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.api.OrderConsumptionApi;
import com.minutemart.quickcommerce.inventory.api.PickAllocationApi;
import com.minutemart.quickcommerce.inventory.internal.entity.StockMovement;
import com.minutemart.quickcommerce.inventory.internal.enums.MovementType;
import com.minutemart.quickcommerce.inventory.internal.repository.OrderConsumptionRepository.Lot;
import com.minutemart.quickcommerce.inventory.internal.repository.OrderConsumptionRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockMovementRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockRepository;
import com.minutemart.quickcommerce.store.api.StoreStockApi;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OrderConsumptionService implements OrderConsumptionApi {
    private final OrderConsumptionRepository reservations;
    private final PickAllocationApi allocations;
    private final StockRepository stocks;
    private final StockMovementRepository movements;
    private final StoreStockApi stores;

    @Override
    @Transactional
    public Result consume(Removal removal) {
        var hold = reservations.lock(removal).orElse(null);
        if (hold == null) {
            return Result.REJECTED;
        }
        var lots = reservations.lots(removal.reservationId());
        if (lots.isEmpty() || lots.size() != removal.packsByAllocation().size()
                || lots.stream().anyMatch(lot -> !Objects.equals(
                        removal.packsByAllocation().get(lot.allocationId()), lot.quantity()))) {
            return Result.REJECTED;
        }
        // A committed operation stays successful even if the deadline or assignment has since changed.
        if ("CONSUMED".equals(hold.status())) {
            return hold.matches(removal) ? Result.CONSUMED : Result.REJECTED;
        }
        if (!"CONFIRMED".equals(hold.status()) || !removal.deadline().isAfter(Instant.now())) {
            return Result.REJECTED;
        }

        stores.requireKeeper(removal.storeId(), removal.actorId(), Set.of(removal.authorizedRole()));
        var lines = allocations.confirmed(removal.storeId(), removal.orderId(), removal.reservationId());
        if (lines.size() != lots.size() || lines.stream().anyMatch(line -> !line.eligible())) {
            return Result.REJECTED;
        }
        var now = Instant.now();
        if (!removal.deadline().isAfter(now)) {
            return Result.REJECTED;
        }
        post(removal, lots, now);
        reservations.complete(removal, hold.version());
        return Result.CONSUMED;
    }

    private void post(Removal removal, List<Lot> lots, Instant now) {
        for (var lot : lots) {
            var stock = stocks.lockById(lot.stockId());
            stock.consumeReserved(lot.quantity());
            movements.save(new StockMovement(lot.stockId(), MovementType.ORDER_OUT,
                    lot.allocationId(), lot.quantity(), removal.actorId(), now));
            // Eligibility was checked against the locked store and active bin in this transaction.
            BigDecimal volume = lot.packVolumeM3().multiply(BigDecimal.valueOf(lot.quantity()));
            stores.adjust(removal.storeId(), stock.getBinId(), null, volume.negate(), removal.actorId());
        }
        stocks.flush();
    }
}
