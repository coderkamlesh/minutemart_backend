package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.dto.Suggestion;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferActor;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import com.minutemart.quickcommerce.store.api.StoreDemandApi;
import com.minutemart.quickcommerce.store.api.StoreTransferApi;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.support.DataAccessUtils;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class SuggestionService {
    private final StoreDemandApi stores;
    private final StoreTransferApi access;
    private final SuggestionEvaluation evaluation;
    private final NamedParameterJdbcTemplate db;

    private static final String SELECT = """
            SELECT id,warehouse_id,sku_id,reorder_level,maximum_stock_level,available_quantity,incoming_quantity,
                   suggested_quantity,status,replenishment_request_id,version
            FROM inventory.replenishment_suggestion WHERE store_id=:store
            """;

    private void authorize(UUID store, TransferActor actor) {
        stores.lockSource(store);
        access.requireManager(store, actor.accountId(), actor.roles());
    }

    public List<Suggestion> list(UUID store, TransferActor actor, int page) {
        authorize(store, actor);
        if (page < 0) {
            throw new TransferException(TransferError.TRANSFER_PAGE_INVALID);
        }
        return db.query(SELECT + " AND status='OPEN' ORDER BY id LIMIT 100 OFFSET :offset",
                new MapSqlParameterSource("store", store)
                        .addValue("offset", page * 100L),
                new DataClassRowMapper<>(Suggestion.class));
    }

    public Suggestion get(UUID store, TransferActor actor, UUID id) {
        authorize(store, actor);
        return find(store, id);
    }

    private Suggestion find(UUID store, UUID id) {
        return DataAccessUtils.optionalResult(db.query(SELECT + " AND id=:id",
                new MapSqlParameterSource("store", store)
                        .addValue("id", id),
                new DataClassRowMapper<>(Suggestion.class))).orElseThrow(SuggestionService::changed);
    }

    public int refresh(UUID store, TransferActor actor) {
        authorize(store, actor);
        return refresh(store);
    }

    public int refresh(UUID store) {
        var current = evaluation.evaluate(store);
        var saved = db.query(SELECT + " AND status IN ('OPEN','DISMISSED')",
                new MapSqlParameterSource("store", store),
                new DataClassRowMapper<>(Suggestion.class));
        int count = current.size();
        for (var old : saved) {
            if (SuggestionEvaluation.same(old, current.get(old.skuId()))) {
                current.remove(old.skuId());
                db.update("UPDATE inventory.replenishment_suggestion SET evaluated_at=CURRENT_TIMESTAMP WHERE id=:id",
                        new MapSqlParameterSource("id", old.id()));
            } else {
                db.update("""
                        UPDATE inventory.replenishment_suggestion SET status='OBSOLETE',version=version+1,
                            updated_at=CURRENT_TIMESTAMP WHERE id=:id
                        """,
                        new MapSqlParameterSource("id", old.id()));
            }
        }
        for (var row : current.values()) {
            db.update("""
                    INSERT INTO inventory.replenishment_suggestion
                        (id,store_id,warehouse_id,sku_id,reorder_level,maximum_stock_level,available_quantity,
                         incoming_quantity,suggested_quantity,status) VALUES (:id,:store,:warehouse,:sku,:reorder,:maximum,:available,:incoming,:suggested,'OPEN')
                    """,
                    new MapSqlParameterSource("id", UUID.randomUUID())
                            .addValue("store", store)
                            .addValue("warehouse", row.warehouseId())
                            .addValue("sku", row.skuId())
                            .addValue("reorder", row.reorderLevel())
                            .addValue("maximum", row.maximumStockLevel())
                            .addValue("available", row.availableQuantity())
                            .addValue("incoming", row.incomingQuantity())
                            .addValue("suggested", row.suggestedQuantity()));
        }
        return count;
    }

    public Suggestion dismiss(UUID store, TransferActor actor, UUID id, long version) {
        authorize(store, actor);
        if (db.update("""
                UPDATE inventory.replenishment_suggestion SET status='DISMISSED',version=version+1,updated_at=CURRENT_TIMESTAMP
                WHERE store_id=:store AND id=:id AND version=:version AND status='OPEN'
                """,
                new MapSqlParameterSource("store", store)
                        .addValue("id", id)
                        .addValue("version", version)) != 1) {
            throw changed();
        }
        return find(store, id);
    }

    // This transaction writes only Store data. The inventory marker can be retried after a lost response.
    public UUID draft(UUID store, TransferActor actor, Suggestion.Conversion input) {
        authorize(store, actor);
        var ordered = input.selections().stream().sorted(Comparator.comparing(Suggestion.Selection::id)).toList();
        if (ordered.stream().map(Suggestion.Selection::id).distinct().count() != ordered.size()) {
            throw changed();
        }
        var key = "suggest:" + TransferRequestHash.digest(ordered.toString());
        var prior = stores.existing(store, key);
        if (prior.isPresent()) {
            return prior.get();
        }
        var current = evaluation.evaluate(store);
        var lines = new ArrayList<StoreDemandApi.DraftLine>();
        for (var selected : ordered) {
            var row = find(store, selected.id());
            if (!row.status().equals("OPEN") || row.version() != selected.version()
                    || !SuggestionEvaluation.same(row, current.get(row.skuId()))) {
                throw changed();
            }
            lines.add(new StoreDemandApi.DraftLine(row.skuId(), row.suggestedQuantity()));
        }
        return stores.draft(store, actor.accountId(), actor.roles(), key, List.copyOf(lines));
    }

    public UUID converted(UUID store, Suggestion.Conversion input, UUID request) {
        stores.lockSource(store);
        for (var line : input.selections()) {
            db.update("""
                    UPDATE inventory.replenishment_suggestion SET status='CONVERTED',version=version+1,
                        replenishment_request_id=:request,updated_at=CURRENT_TIMESTAMP
                    WHERE store_id=:store AND id=:id AND status<>'CONVERTED'
                    """,
                    new MapSqlParameterSource("request", request)
                            .addValue("store", store)
                            .addValue("id", line.id()));
        }
        return request;
    }

    private static TransferException changed() {
        return new TransferException(TransferError.DEMAND_CHANGED);
    }
}
