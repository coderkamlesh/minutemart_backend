package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.dto.CreatePutawayRequest;
import com.minutemart.quickcommerce.warehouse.internal.entity.Putaway;
import com.minutemart.quickcommerce.warehouse.internal.entity.PutawayItem;
import com.minutemart.quickcommerce.warehouse.internal.entity.WarehouseBin;
import com.minutemart.quickcommerce.warehouse.internal.entity.WarehouseZone;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseErrorCode;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseStatus;
import com.minutemart.quickcommerce.warehouse.internal.exception.WarehouseException;
import com.minutemart.quickcommerce.warehouse.internal.repository.WarehouseBinRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.WarehouseZoneRepository;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PutawayAllocation {
    private final WarehouseBinRepository bins;
    private final WarehouseZoneRepository zones;

    private record Destination(UUID batchId, UUID binId) {}

    List<PutawayItem> allocate(Putaway putaway, List<CreatePutawayRequest.Line> lines,
            Map<UUID, PutawayBatches.Batch> batches) {
        var ids = lines.stream().map(CreatePutawayRequest.Line::binId).collect(Collectors.toSet());
        var active = bins.activeBins(putaway.getWarehouseId(), ids, WarehouseStatus.ACTIVE).stream()
                .collect(Collectors.toMap(WarehouseBin::getId, Function.identity()));
        if (active.size() != ids.size()) {
            throw invalidBin();
        }
        var zoneIds = active.values().stream().map(WarehouseBin::getZoneId).collect(Collectors.toSet());
        var storage = zones.findByWarehouseIdAndIdIn(putaway.getWarehouseId(), zoneIds).stream()
                .collect(Collectors.toMap(WarehouseZone::getId, zone -> zone.getStorageType().name()));
        var today = putaway.getCompletedAt().atZone(ZoneId.of("Asia/Kolkata")).toLocalDate();
        var destinations = new HashSet<Destination>();
        var allocations = new ArrayList<PutawayItem>(lines.size());
        for (var line : lines) {
            var batch = batches.get(line.goodsReceiptItemId());
            if (batch == null) {
                throw PutawayBatches.invalid();
            }
            var bin = active.get(line.binId());
            if (!batch.orderLine().getStorageType().equals(storage.get(bin.getZoneId()))) {
                throw invalidBin();
            }
            if (!destinations.add(new Destination(line.goodsReceiptItemId(), line.binId()))) {
                throw new WarehouseException(HttpStatus.BAD_REQUEST, WarehouseErrorCode.PUTAWAY_DUPLICATE_LINE);
            }
            batch.item().allocate(line.quantity(), today);
            var volume = batch.captureVolume();
            bin.occupy(volume.multiply(BigDecimal.valueOf(line.quantity())), putaway.getCompletedBy());
            allocations.add(new PutawayItem(putaway.getId(), allocations.size() + 1,
                    line.goodsReceiptItemId(), line.binId(), line.quantity(), volume));
        }
        return allocations;
    }

    private static WarehouseException invalidBin() {
        return new WarehouseException(HttpStatus.CONFLICT, WarehouseErrorCode.PUTAWAY_BIN_INVALID);
    }
}
