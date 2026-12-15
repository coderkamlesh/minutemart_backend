package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.dto.TransferActor;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import com.minutemart.quickcommerce.inventory.internal.repository.StockLocationRepository;
import com.minutemart.quickcommerce.store.api.StoreStockApi;
import com.minutemart.quickcommerce.store.api.StoreTransferApi;
import com.minutemart.quickcommerce.warehouse.api.WarehouseStockApi;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StockSites {
    private final StoreStockApi stores;
    private final WarehouseStockApi warehouses;
    private final StoreTransferApi managers;
    private final StockLocationRepository locations;

    UUID read(StockSite site, TransferActor actor) {
        if (site.store()) {
            stores.requireRead(site.id(), actor.accountId(), actor.roles());
        } else {
            warehouses.requireRead(site.id(), actor.accountId(), actor.roles());
        }
        return location(site);
    }

    UUID keeper(StockSite site, TransferActor actor) {
        if (site.store()) {
            stores.requireKeeper(site.id(), actor.accountId(), actor.roles());
        } else {
            warehouses.requireKeeper(site.id(), actor.accountId(), actor.roles());
        }
        return location(site);
    }

    void requireManager(StockSite site, TransferActor actor) {
        if (site.store()) {
            managers.requireManager(site.id(), actor.accountId(), actor.roles());
        } else {
            warehouses.requireManager(site.id(), actor.accountId(), actor.roles());
        }
    }

    UUID manager(StockSite site, TransferActor actor) {
        requireManager(site, actor);
        return location(site);
    }

    private UUID location(StockSite site) {
        var id = locations.locationId(site.type(), site.id());
        if (id == null) {
            throw new TransferException(TransferError.STOCK_INVALID);
        }
        return id;
    }

    void adjust(StockSite site, UUID bin, BigDecimal delta, UUID actor) {
        if (site.store()) {
            stores.adjust(site.id(), bin, null, delta, actor);
        } else {
            warehouses.adjust(site.id(), bin, delta, actor);
        }
    }

    Map<UUID, BigDecimal> occupancy(StockSite site) {
        return site.store() ? stores.occupancy(site.id()) : warehouses.occupancy(site.id());
    }
}
