package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.internal.dto.StockAudit;
import com.minutemart.quickcommerce.inventory.internal.enums.AuditKind;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class StockAuditRepository {
    private final JdbcClient db;

    private static String headers(AuditKind kind) {
        return "SELECT id,status,requested_by,version FROM inventory." + kind.table() + " WHERE stock_location_id=?";
    }

    public List<StockAudit.Header> list(AuditKind kind, UUID location, int page) {
        if (page < 0) {
            throw new TransferException(TransferError.TRANSFER_PAGE_INVALID);
        }
        return db.sql(headers(kind) + " ORDER BY created_at DESC,id LIMIT 100 OFFSET ?")
                .params(location, page * 100L).query(StockAudit.Header.class).list();
    }

    public StockAudit.Header get(AuditKind kind, UUID location, UUID id) {
        return db.sql(headers(kind) + " AND id=?").params(location, id).query(StockAudit.Header.class)
                .optional().orElseThrow(() -> new TransferException(TransferError.STOCK_INVALID));
    }

    public Optional<UUID> replay(AuditKind kind, UUID location, String key, String hash) {
        return db.sql("SELECT id,request_hash FROM inventory." + kind.table()
                        + " WHERE stock_location_id=? AND idempotency_key=?").params(location, key)
                .query((rs, row) -> {
                    if (!hash.equals(rs.getString(2))) {
                        throw new TransferException(TransferError.TRANSFER_CONFLICT);
                    }
                    return rs.getObject(1, UUID.class);
                }).optional();
    }

    public List<StockAudit.Balance> items(UUID id) {
        return db.sql("""
                SELECT i.stock_id,s.sku_id,s.bin_id,s.batch_id,i.expected_quantity,i.counted_quantity,
                       i.counted_quantity-i.expected_quantity variance,i.stock_version
                FROM inventory.stock_count_item i JOIN inventory.stock s ON s.id=i.stock_id
                WHERE i.stock_count_id=? ORDER BY i.stock_id
                """).param(id).query(StockAudit.Balance.class).list();
    }

    public List<StockAudit.Change> changes(AuditKind kind, UUID id) {
        String filter = kind == AuditKind.COUNT
                ? "count_item_id IN (SELECT id FROM inventory.stock_count_item WHERE stock_count_id=?)" : "id=?";
        return db.sql("SELECT stock_id,stock_version,quantity_delta,reason_type,reason FROM inventory.stock_adjustment WHERE "
                + filter).param(id).query(StockAudit.Change.class).list();
    }

    public void log(AuditKind kind, UUID id, long version, String from, String to, String action, UUID actor, String reason) {
        db.sql("INSERT INTO inventory." + kind.table() + "_history (id," + kind.table()
                + "_id,version,previous_status,new_status,action,actor,reason) VALUES (?,?,?,?,?,?,?,?)")
                .params(UUID.randomUUID(), id, version, from, to, action, actor, reason).update();
    }

    public List<StockAudit.History> history(AuditKind kind, UUID id) {
        return db.sql("SELECT version,action,previous_status,new_status,actor,reason,occurred_at FROM inventory."
                        + kind.table() + "_history WHERE " + kind.table() + "_id=? ORDER BY version DESC")
                .param(id).query(StockAudit.History.class).list();
    }

    public void advance(AuditKind kind, StockAudit.Header current, String status, String action, UUID actor, String reason) {
        String extra = switch (action) {
            case "start" -> ",started_at=CURRENT_TIMESTAMP";
            case "submit" -> ",submitted_at=CURRENT_TIMESTAMP";
            case "approve", "reject" -> ",reviewed_at=CURRENT_TIMESTAMP,reviewed_by=:actor";
            default -> "";
        };
        if ("COMPLETED".equals(status)) {
            extra += ",completed_at=CURRENT_TIMESTAMP";
        }
        int updated = db.sql("UPDATE inventory." + kind.table() + " SET status=:status,version=version+1"
                        + extra + " WHERE id=:id AND version=:version")
                .param("status", status).param("actor", actor).param("id", current.id())
                .param("version", current.version()).update();
        if (updated != 1) {
            throw new TransferException(TransferError.STOCK_CONFLICT);
        }
        log(kind, current.id(), current.version() + 1, current.status(), status, action, actor, reason);
    }
}
