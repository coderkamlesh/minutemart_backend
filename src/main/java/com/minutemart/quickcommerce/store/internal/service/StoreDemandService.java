package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.store.api.StoreDemandApi;
import com.minutemart.quickcommerce.store.internal.dto.CreateReplenishmentRequest;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentDraft;
import com.minutemart.quickcommerce.store.internal.dto.StoreActor;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentPriority;
import com.minutemart.quickcommerce.warehouse.api.WarehouseEligibilityApi;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.support.DataAccessUtils;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StoreDemandService implements StoreDemandApi {
    private final StoreLocations locations;
    private final WarehouseEligibilityApi warehouses;
    private final AssortmentEligibility eligibility;
    private final ReplenishmentService requests;
    private final NamedParameterJdbcTemplate db;

    public List<UUID> storesAfter(UUID cursor) {
        return db.queryForList("""
                SELECT id FROM store.dark_store WHERE (CAST(:cursor AS uuid) IS NULL OR id>:cursor) ORDER BY id LIMIT 100
                """,
                new MapSqlParameterSource("cursor", cursor), UUID.class);
    }

    public UUID lockSource(UUID store) {
        var owner = locations.lock(store);
        var warehouse = owner.getReplenishmentWarehouseId();
        return owner.getStatus() == DarkStoreStatus.ACTIVE && warehouses.isActive(warehouse) ? warehouse : null;
    }

    public Supply supply(UUID store, int offset) {
        var source = lockSource(store);
        var rows = db.query("""
                SELECT sku_id,reorder_level,maximum_stock_level FROM store.store_assortment
                WHERE store_id=:store ORDER BY sku_id LIMIT 500 OFFSET :offset
                """,
                new MapSqlParameterSource("store", store)
                        .addValue("offset", offset),
                new DataClassRowMapper<>(Level.class));
        var ids = new HashSet<UUID>();
        rows.forEach(line -> ids.add(line.skuId()));
        var eligible = source == null ? Set.<UUID>of() : eligibility.eligibleSkuIds(store, ids);
        var levels = rows.stream().map(row -> eligible.contains(row.skuId())
                ? row : new Level(row.skuId(), 0, 0)).toList();
        return new Supply(source, levels, offset == 0 ? demand(store) : List.of());
    }

    private final ReplenishmentReplay approvals;

    public List<Demand> settledApprovals(UUID store) {
        locations.lock(store);
        return db.query("""
                SELECT r.id request_id,i.id item_id,i.sku_id,i.approved_quantity
                FROM store.replenishment_request r JOIN store.replenishment_request_item i ON i.request_id=r.id
                WHERE r.store_id=:store AND i.approved_quantity>0 AND r.reviewed_at<=CURRENT_TIMESTAMP-interval '5 minutes'
                """,
                new MapSqlParameterSource("store", store),
                new DataClassRowMapper<>(Demand.class));
    }

    public void replay(UUID store, UUID request) {
        if (!db.queryForObject("SELECT EXISTS(SELECT 1 FROM store.replenishment_request WHERE store_id=:store AND id=:request)",
                new MapSqlParameterSource("store", store)
                        .addValue("request", request), Boolean.class)) {
            throw new IllegalStateException("Approval outside store scope");
        }
        approvals.replay(request);
    }

    private List<Demand> demand(UUID store) {
        return db.query("""
                SELECT r.id request_id,i.id item_id,i.sku_id,i.approved_quantity
                FROM store.replenishment_request r JOIN store.replenishment_request_item i ON i.request_id=r.id
                WHERE r.store_id=:store AND (r.status IN ('DRAFT','SUBMITTED') OR i.approved_quantity>0)
                """,
                new MapSqlParameterSource("store", store),
                new DataClassRowMapper<>(Demand.class));
    }

    public Optional<UUID> existing(UUID store, String key) {
        return DataAccessUtils.optionalResult(db.queryForList("SELECT id FROM store.replenishment_request WHERE store_id=:store AND idempotency_key=:key",
                new MapSqlParameterSource("store", store)
                        .addValue("key", key), UUID.class));
    }

    public UUID draft(UUID store, UUID actor, Set<String> roles, String key, List<DraftLine> lines) {
        var items = lines.stream().map(line -> new ReplenishmentDraft.Line(line.skuId(), line.quantity())).toList();
        var draft = new ReplenishmentDraft(ReplenishmentPriority.NORMAL, items);
        return requests.createDraft(store, new StoreActor(actor, roles),
                new CreateReplenishmentRequest(key, draft)).details().request().id();
    }
}
