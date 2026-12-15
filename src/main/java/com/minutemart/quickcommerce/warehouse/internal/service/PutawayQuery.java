package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.warehouse.internal.dto.EligibleBin;
import com.minutemart.quickcommerce.warehouse.internal.dto.EligibleBinPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.GoodsReceiptLine;
import com.minutemart.quickcommerce.warehouse.internal.dto.GoodsReceiptPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.GoodsReceiptSummary;
import com.minutemart.quickcommerce.warehouse.internal.dto.PutawayDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.PutawayLine;
import com.minutemart.quickcommerce.warehouse.internal.dto.PutawayPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.PutawayReceiptSummary;
import com.minutemart.quickcommerce.warehouse.internal.dto.PutawaySummary;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReceivingActor;
import com.minutemart.quickcommerce.warehouse.internal.entity.Putaway;
import com.minutemart.quickcommerce.warehouse.internal.entity.WarehouseBin;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseStatus;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.GoodsReceiptRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.PutawayItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.PutawayRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.WarehouseBinRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class PutawayQuery {
    private static final ZoneId RECEIVING_ZONE = ZoneId.of("Asia/Kolkata");

    private final WarehouseStaffAccess access;
    private final StorageLocations locations;
    private final GoodsReceiptRepository receipts;
    private final PutawayBatches batches;
    private final WarehouseBinRepository bins;
    private final PutawayRepository putaways;
    private final PutawayItemRepository items;

    public GoodsReceiptPage pending(UUID warehouseId, ReceivingActor actor, int page, int size) {
        access.requirePutawayRead(warehouseId, actor);
        var result = receipts.pendingPutaway(warehouseId, LocalDate.now(RECEIVING_ZONE),
                WarehousePaging.request(page, size));
        return new GoodsReceiptPage(result.getContent().stream().map(GoodsReceiptSummary::from).toList(),
                page, size, result.getTotalElements());
    }

    public PutawayReceiptSummary summary(UUID warehouseId, UUID receiptId, ReceivingActor actor) {
        access.requirePutawayRead(warehouseId, actor);
        var receipt = batches.receipt(warehouseId, receiptId);
        var today = LocalDate.now(RECEIVING_ZONE);
        var lines = batches.load(receipt).values().stream().map(batch -> {
            var item = batch.item();
            return PutawayReceiptSummary.Batch.builder()
                    .item(GoodsReceiptLine.from(item))
                    .skuName(batch.orderLine().getSkuName())
                    .storageType(batch.orderLine().getStorageType())
                    .allocatedQuantity(item.getAllocatedQuantity())
                    .remainingQuantity(item.remainingToAllocate())
                    .packVolumeM3(batch.volume())
                    .expired(item.getExpiryDate() != null && item.getExpiryDate().isBefore(today))
                    .build();
        }).toList();
        return new PutawayReceiptSummary(GoodsReceiptSummary.from(receipt), lines);
    }

    public EligibleBinPage eligible(UUID warehouseId, UUID receiptId, UUID batchId, ReceivingActor actor,
            int page, int size) {
        access.requirePutawayRead(warehouseId, actor);
        StorageLocations.requireActive(locations.find(warehouseId).getStatus());
        var receipt = batches.receipt(warehouseId, receiptId);
        var batch = batches.load(receipt).get(batchId);
        if (batch == null) {
            throw PutawayBatches.invalid();
        }
        batch.item().requireAllocatable(1, LocalDate.now(RECEIVING_ZONE));
        var volume = batch.requireVolume();
        var storage = StorageType.valueOf(batch.orderLine().getStorageType());
        var result = bins.eligible(warehouseId, WarehouseStatus.ACTIVE, storage, volume,
                WarehousePaging.request(page, size));
        int remaining = batch.item().remainingToAllocate();
        return new EligibleBinPage(result.getContent().stream().map(bin -> eligibleBin(bin, volume, remaining)).toList(),
                page, size, result.getTotalElements());
    }

    private static EligibleBin eligibleBin(WarehouseBin bin, BigDecimal volume, int remaining) {
        var free = bin.getCapacityM3().subtract(bin.getOccupiedVolumeM3());
        int packs = free.divideToIntegralValue(volume).min(BigDecimal.valueOf(remaining)).intValueExact();
        return EligibleBin.builder()
                .binId(bin.getId())
                .binCode(bin.getBinCode())
                .zoneId(bin.getZoneId())
                .availableVolumeM3(free)
                .packVolumeM3(volume)
                .allocatableQuantity(packs)
                .build();
    }

    public PutawayPage list(UUID warehouseId, UUID receiptId, ReceivingActor actor, int page, int size) {
        access.requirePutawayRead(warehouseId, actor);
        if (receiptId != null) {
            batches.receipt(warehouseId, receiptId);
        }
        var result = putaways.list(warehouseId, receiptId, WarehousePaging.request(page, size));
        return new PutawayPage(result.getContent().stream().map(PutawaySummary::from).toList(),
                page, size, result.getTotalElements());
    }

    public PutawayDetails details(UUID warehouseId, UUID id, ReceivingActor actor) {
        access.requirePutawayRead(warehouseId, actor);
        var putaway = putaways.findByIdAndWarehouseId(id, warehouseId).orElseThrow(() ->
                new WarehouseException(HttpStatus.NOT_FOUND, WarehouseErrorCode.PUTAWAY_NOT_FOUND));
        return detailsOf(putaway);
    }

    PutawayDetails detailsOf(Putaway putaway) {
        var lines = items.findByPutawayIdOrderByLineNumberAsc(putaway.getId());
        return new PutawayDetails(PutawaySummary.from(putaway), lines.stream().map(PutawayLine::from).toList());
    }
}
