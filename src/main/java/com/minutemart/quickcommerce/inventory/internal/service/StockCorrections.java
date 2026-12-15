package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.dto.StockAudit;
import com.minutemart.quickcommerce.inventory.internal.entity.Stock;
import com.minutemart.quickcommerce.inventory.internal.entity.StockMovement;
import com.minutemart.quickcommerce.inventory.internal.enums.AdjustmentReason;
import com.minutemart.quickcommerce.inventory.internal.enums.AuditKind;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import com.minutemart.quickcommerce.inventory.internal.repository.StockAuditRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockMovementRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockQueries;
import com.minutemart.quickcommerce.inventory.internal.repository.StockRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StockCorrections {
    private final StockRepository stocks;
    private final StockQueries stockQueries;
    private final StockMovementRepository movements;
    private final StockAuditRepository audits;
    private final StockSites sites;
    private final NamedParameterJdbcTemplate db;

    UUID request(UUID location, UUID requester, StockAudit.Adjustment input, String hash, UUID countId) {
        var stock = balance(location, input.stockId());
        validate(stock, input.reasonType(), input.quantityDelta());
        UUID id = UUID.randomUUID();
        db.update("""
                INSERT INTO inventory.stock_adjustment
                (id,stock_location_id,status,idempotency_key,request_hash,requested_by,stock_id,stock_version,
                 quantity_delta,reason_type,reason,count_item_id)
                VALUES (:id,:location,'PENDING_APPROVAL',:key,:hash,:requester,:stock,:version,:delta,:type,:reason,
                    (SELECT id FROM inventory.stock_count_item WHERE stock_count_id=:countId AND stock_id=:stock))
                """,
                new MapSqlParameterSource("id", id)
                        .addValue("location", location)
                        .addValue("key", input.idempotencyKey())
                        .addValue("hash", hash)
                        .addValue("requester", requester)
                        .addValue("stock", input.stockId())
                        .addValue("version", stock.getVersion())
                        .addValue("delta", input.quantityDelta())
                        .addValue("type", input.reasonType().name())
                        .addValue("reason", input.reason())
                        .addValue("countId", countId));
        audits.log(AuditKind.ADJUSTMENT, id, 0, null, "PENDING_APPROVAL", "create", requester, input.reason());
        return id;
    }

    private Stock balance(UUID location, UUID id) {
        var stock = stocks.lockById(id);
        if (stock == null || !stock.getStockLocationId().equals(location)) {
            throw new TransferException(TransferError.STOCK_INVALID);
        }
        return stock;
    }

    private void validate(Stock stock, AdjustmentReason reason, long delta) {
        if (delta < -(stock.getOnHandQuantity() - stock.getReservedQuantity())
                || delta > Long.MAX_VALUE - stock.getOnHandQuantity()) {
            throw new TransferException(TransferError.STOCK_UNAVAILABLE);
        }
        try {
            reason.movement(delta);
        } catch (IllegalArgumentException ex) {
            throw new TransferException(TransferError.STOCK_INVALID);
        }
    }

    void post(StockSite site, UUID location, UUID id, UUID reviewer) {
        var change = audits.changes(AuditKind.ADJUSTMENT, id).getFirst();
        var stock = balance(location, change.stockId());
        if (stock.getVersion() != change.stockVersion()) {
            throw new TransferException(TransferError.STOCK_CONFLICT);
        }
        var reason = AdjustmentReason.valueOf(change.reasonType());
        long delta = change.quantityDelta();
        validate(stock, reason, delta);
        var lot = stockQueries.transferLots(Set.of(stock.getId())).getFirst();
        boolean expired = InventoryDates.expired(lot.expiryDate(), InventoryDates.today());
        if (reason == AdjustmentReason.EXPIRY && !expired) {
            throw new TransferException(TransferError.STOCK_INVALID);
        }
        sites.adjust(site, stock.getBinId(), lot.packVolumeM3().multiply(BigDecimal.valueOf(delta)), reviewer);
        stock.correct(delta, expired);
        movements.save(new StockMovement(stock.getId(), reason.movement(delta), id, Math.abs(delta), reviewer, Instant.now()));
    }

    void flushBalances() {
        stocks.flush();
    }

    void applyVariance(StockSite site, UUID location, StockAudit.Header count, StockAudit.Balance line, UUID reviewer) {
        var key = "count:" + count.id() + ":" + line.stockId();
        var input = new StockAudit.Adjustment(key, line.stockId(), line.variance(), AdjustmentReason.COUNT_VARIANCE,
                "Physical count " + count.id());
        var id = request(location, count.requestedBy(), input, TransferRequestHash.digest(key), count.id());
        post(site, location, id, reviewer);
        audits.advance(AuditKind.ADJUSTMENT, audits.get(AuditKind.ADJUSTMENT, location, id),
                "APPROVED", "approve", reviewer, input.reason());
    }
}
