package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.dto.StockAudit;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import com.minutemart.quickcommerce.inventory.internal.repository.StockAuditRepository;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PhysicalCounts {
    private final StockAuditRepository audits;
    private final StockCorrections corrections;
    private final JdbcClient db;

    void snapshot(UUID id, UUID site) {
        boolean overlap = db.sql("""
                SELECT EXISTS (SELECT 1 FROM inventory.stock_count c JOIN inventory.stock_count other
                    ON other.stock_location_id=c.stock_location_id AND other.id<>c.id
                    WHERE c.id=? AND other.status IN ('IN_PROGRESS','SUBMITTED')
                    AND (c.bin_id IS NULL OR other.bin_id IS NULL OR c.bin_id=other.bin_id))
                """).param(id).query(Boolean.class).single();
        if (overlap) {
            throw new TransferException(TransferError.STOCK_CONFLICT);
        }
        int rows = db.sql("""
                INSERT INTO inventory.stock_count_item(id,stock_count_id,stock_id,expected_quantity,stock_version)
                SELECT gen_random_uuid(),c.id,s.id,s.on_hand_quantity,s.version
                FROM inventory.stock_count c JOIN inventory.stock s ON c.stock_location_id=s.stock_location_id
                WHERE c.id=? AND s.stock_location_id=? AND (c.bin_id IS NULL OR c.bin_id=s.bin_id)
                """).params(id, site).update();
        if (rows == 0) {
            throw new TransferException(TransferError.STOCK_INVALID);
        }
    }

    void record(UUID id, UUID actor, StockAudit.Readings input) {
        var seen = new HashSet<UUID>();
        for (var line : input.lines()) {
            if (!seen.add(line.stockId()) || db.sql("""
                    UPDATE inventory.stock_count_item SET counted_quantity=?,counted_at=CURRENT_TIMESTAMP,counted_by=?
                    WHERE stock_count_id=? AND stock_id=?
                    """).params(line.quantity(), actor, id, line.stockId()).update() != 1) {
                throw new TransferException(TransferError.STOCK_INVALID);
            }
        }
    }

    List<StockAudit.Balance> check(UUID id) {
        var lines = audits.items(id);
        if (lines.isEmpty() || lines.stream().anyMatch(line -> line.countedQuantity() == null)) {
            throw new TransferException(TransferError.STOCK_INVALID);
        }
        // Block new balance FKs as well as checking versions of existing rows.
        db.sql("""
                SELECT l.id FROM inventory.stock_location l JOIN inventory.stock_count c ON c.stock_location_id=l.id
                WHERE c.id=? FOR UPDATE OF l
                """).param(id).query(UUID.class).single();
        var current = db.sql("""
                SELECT s.id,s.version FROM inventory.stock s JOIN inventory.stock_count c
                    ON c.stock_location_id=s.stock_location_id
                WHERE c.id=? AND (c.bin_id IS NULL OR c.bin_id=s.bin_id) ORDER BY s.id FOR UPDATE OF s
                """).param(id).query((rs, row) -> Map.entry(rs.getObject(1, UUID.class), rs.getLong(2))).list();
        if (current.size() != lines.size()) {
            throw new TransferException(TransferError.STOCK_CONFLICT);
        }
        for (int i = 0; i < lines.size(); i++) {
            var row = current.get(i);
            if (!row.getKey().equals(lines.get(i).stockId()) || row.getValue() != lines.get(i).stockVersion()) {
                throw new TransferException(TransferError.STOCK_CONFLICT);
            }
        }
        return lines;
    }

    void approve(StockSite site, UUID location, StockAudit.Header count, UUID actor) {
        for (var line : check(count.id())) {
            if (line.variance() != 0) {
                corrections.applyVariance(site, location, count, line, actor);
            }
        }
    }
}
