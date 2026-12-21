package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.internal.dto.StockAudit;
import com.minutemart.quickcommerce.inventory.internal.enums.AuditKind;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.support.DataAccessUtils;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class StockAuditRepository {
    private final NamedParameterJdbcTemplate db;

    private static String headers(AuditKind kind) {
        return "SELECT id,status,requested_by,version FROM inventory." + kind.table() + " WHERE stock_location_id=:location";
    }

    public List<StockAudit.Header> list(AuditKind kind, UUID location, int page) {
        if (page < 0) {
            throw new TransferException(TransferError.TRANSFER_PAGE_INVALID);
        }
        return db.query(headers(kind) + " ORDER BY created_at DESC,id LIMIT 100 OFFSET :offset",
                new MapSqlParameterSource("location", location)
                        .addValue("offset", page * 100L),
                new DataClassRowMapper<>(StockAudit.Header.class));
    }

    public StockAudit.Header get(AuditKind kind, UUID location, UUID id) {
        return DataAccessUtils.optionalResult(db.query(headers(kind) + " AND id=:id",
                new MapSqlParameterSource("location", location)
                        .addValue("id", id),
                new DataClassRowMapper<>(StockAudit.Header.class))).orElseThrow(() -> new TransferException(TransferError.STOCK_INVALID));
    }

    public Optional<UUID> replay(AuditKind kind, UUID location, String key, String hash) {
        return DataAccessUtils.optionalResult(db.query("SELECT id,request_hash FROM inventory." + kind.table()
                        + " WHERE stock_location_id=:location AND idempotency_key=:key",
                new MapSqlParameterSource("location", location)
                        .addValue("key", key),
                (rs, row) -> {
                    if (!hash.equals(rs.getString(2))) {
                        throw new TransferException(TransferError.TRANSFER_CONFLICT);
                    }
                    return rs.getObject(1, UUID.class);
                }));
    }

    public List<StockAudit.Balance> items(UUID id) {
        return db.query("""
                SELECT i.stock_id,s.sku_id,s.bin_id,s.batch_id,i.expected_quantity,i.counted_quantity,
                       i.counted_quantity-i.expected_quantity variance,i.stock_version
                FROM inventory.stock_count_item i JOIN inventory.stock s ON s.id=i.stock_id
                WHERE i.stock_count_id=:id ORDER BY i.stock_id
                """,
                new MapSqlParameterSource("id", id),
                new DataClassRowMapper<>(StockAudit.Balance.class));
    }

    public List<StockAudit.Change> changes(AuditKind kind, UUID id) {
        String filter = kind == AuditKind.COUNT
                ? "count_item_id IN (SELECT id FROM inventory.stock_count_item WHERE stock_count_id=:id)" : "id=:id";
        return db.query("SELECT stock_id,stock_version,quantity_delta,reason_type,reason FROM inventory.stock_adjustment WHERE "
                + filter,
                new MapSqlParameterSource("id", id),
                new DataClassRowMapper<>(StockAudit.Change.class));
    }

    public void log(AuditKind kind, UUID id, long version, String from, String to, String action, UUID actor, String reason) {
        db.update("INSERT INTO inventory." + kind.table() + "_history (id," + kind.table()
                + "_id,version,previous_status,new_status,action,actor,reason) VALUES (:historyId,:id,:version,:previousStatus,:newStatus,:action,:actor,:reason)",
                new MapSqlParameterSource("historyId", UUID.randomUUID())
                        .addValue("id", id)
                        .addValue("version", version)
                        .addValue("previousStatus", from)
                        .addValue("newStatus", to)
                        .addValue("action", action)
                        .addValue("actor", actor)
                        .addValue("reason", reason));
    }

    public List<StockAudit.History> history(AuditKind kind, UUID id) {
        return db.query("SELECT version,action,previous_status,new_status,actor,reason,occurred_at FROM inventory."
                        + kind.table() + "_history WHERE " + kind.table() + "_id=:id ORDER BY version DESC",
                new MapSqlParameterSource("id", id),
                new DataClassRowMapper<>(StockAudit.History.class));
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
        int updated = db.update("UPDATE inventory." + kind.table() + " SET status=:status,version=version+1"
                        + extra + " WHERE id=:id AND version=:version",
                new MapSqlParameterSource("status", status)
                        .addValue("actor", actor)
                        .addValue("id", current.id())
                        .addValue("version", current.version()));
        if (updated != 1) {
            throw new TransferException(TransferError.STOCK_CONFLICT);
        }
        log(kind, current.id(), current.version() + 1, current.status(), status, action, actor, reason);
    }
}
