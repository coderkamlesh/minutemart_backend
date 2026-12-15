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
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class SuggestionService {
    private final StoreDemandApi stores;
    private final StoreTransferApi access;
    private final SuggestionEvaluation evaluation;
    private final JdbcClient db;

    private static final String SELECT = """
            SELECT id,warehouse_id,sku_id,reorder_level,maximum_stock_level,available_quantity,incoming_quantity,
                   suggested_quantity,status,replenishment_request_id,version
            FROM inventory.replenishment_suggestion WHERE store_id=?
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
        return db.sql(SELECT + " AND status='OPEN' ORDER BY id LIMIT 100 OFFSET ?")
                .params(store, page * 100L).query(Suggestion.class).list();
    }

    public Suggestion get(UUID store, TransferActor actor, UUID id) {
        authorize(store, actor);
        return find(store, id);
    }

    private Suggestion find(UUID store, UUID id) {
        return db.sql(SELECT + " AND id=?").params(store, id).query(Suggestion.class)
                .optional().orElseThrow(SuggestionService::changed);
    }

    public int refresh(UUID store, TransferActor actor) {
        authorize(store, actor);
        return refresh(store);
    }

    public int refresh(UUID store) {
        var current = evaluation.evaluate(store);
        var saved = db.sql(SELECT + " AND status IN ('OPEN','DISMISSED')").param(store).query(Suggestion.class).list();
        int count = current.size();
        for (var old : saved) {
            if (SuggestionEvaluation.same(old, current.get(old.skuId()))) {
                current.remove(old.skuId());
                db.sql("UPDATE inventory.replenishment_suggestion SET evaluated_at=CURRENT_TIMESTAMP WHERE id=?")
                        .param(old.id()).update();
            } else {
                db.sql("""
                        UPDATE inventory.replenishment_suggestion SET status='OBSOLETE',version=version+1,
                            updated_at=CURRENT_TIMESTAMP WHERE id=?
                        """).param(old.id()).update();
            }
        }
        for (var row : current.values()) {
            db.sql("""
                    INSERT INTO inventory.replenishment_suggestion
                        (id,store_id,warehouse_id,sku_id,reorder_level,maximum_stock_level,available_quantity,
                         incoming_quantity,suggested_quantity,status) VALUES (?,?,?,?,?,?,?,?,?,'OPEN')
                    """).params(UUID.randomUUID(), store, row.warehouseId(), row.skuId(), row.reorderLevel(),
                    row.maximumStockLevel(), row.availableQuantity(), row.incomingQuantity(), row.suggestedQuantity()).update();
        }
        return count;
    }

    public Suggestion dismiss(UUID store, TransferActor actor, UUID id, long version) {
        authorize(store, actor);
        if (db.sql("""
                UPDATE inventory.replenishment_suggestion SET status='DISMISSED',version=version+1,updated_at=CURRENT_TIMESTAMP
                WHERE store_id=? AND id=? AND version=? AND status='OPEN'
                """).params(store, id, version).update() != 1) {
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
            db.sql("""
                    UPDATE inventory.replenishment_suggestion SET status='CONVERTED',version=version+1,
                        replenishment_request_id=?,updated_at=CURRENT_TIMESTAMP
                    WHERE store_id=? AND id=? AND status<>'CONVERTED'
                    """).params(request, store, line.id()).update();
        }
        return request;
    }

    private static TransferException changed() {
        return new TransferException(TransferError.DEMAND_CHANGED);
    }
}
