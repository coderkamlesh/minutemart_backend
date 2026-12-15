package com.minutemart.quickcommerce.warehouse.internal.service;

import com.minutemart.quickcommerce.warehouse.internal.dto.CreatePutawayRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.PutawayDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.PutawayLine;
import com.minutemart.quickcommerce.warehouse.internal.dto.PutawaySummary;
import com.minutemart.quickcommerce.warehouse.internal.dto.ReceivingActor;
import com.minutemart.quickcommerce.warehouse.internal.entity.Putaway;
import com.minutemart.quickcommerce.warehouse.internal.repository.PutawayItemRepository;
import com.minutemart.quickcommerce.warehouse.internal.repository.PutawayRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PutawayService {
    private final WarehouseStaffAccess access;
    private final PutawayRepository putaways;
    private final PutawayItemRepository items;
    private final PutawayBatches batches;
    private final PutawayAllocation allocation;
    private final PutawayQuery query;
    private final PutawayHandover handover;

    public record Result(PutawayDetails details, boolean created) {}

    @Transactional
    public Result complete(UUID warehouseId, ReceivingActor actor, CreatePutawayRequest request) {
        // The assignment guard locks the warehouse before replay, quantity and capacity checks.
        access.requireStoreKeeper(warehouseId, actor);
        var hash = PutawayRequestHash.of(request);
        var replay = putaways.findByWarehouseIdAndIdempotencyKey(warehouseId, request.idempotencyKey());
        if (replay.isPresent()) {
            var existing = replay.get();
            existing.requireMatchingRequest(hash);
            return new Result(query.detailsOf(existing), false);
        }
        var receipt = batches.receipt(warehouseId, request.goodsReceiptId());
        var available = batches.load(receipt);
        var putaway = putaways.saveAndFlush(new Putaway(warehouseId, receipt.getId(),
                request.idempotencyKey(), hash, actor.accountId()));
        var lines = allocation.allocate(putaway, request.lines(), available);
        var saved = lines.stream().map(items::save).map(PutawayLine::from).toList();
        // The handover reads the persisted line snapshots through JDBC.
        items.flush();
        handover.publish(putaway, saved.size());
        return new Result(new PutawayDetails(PutawaySummary.from(putaway), saved), true);
    }
}
