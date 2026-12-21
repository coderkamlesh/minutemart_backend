package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.dto.Reconciliation;
import com.minutemart.quickcommerce.inventory.internal.dto.StockAudit;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferActor;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import java.math.BigDecimal;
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
public class ReconciliationService {
    private final StockSites sites;
    private final InventoryInspection inspection;
    private final NamedParameterJdbcTemplate db;

    private static final String RUNS = """
            SELECT id,status,issue_count,started_at,completed_at FROM inventory.reconciliation_run
            WHERE site_type=:siteType AND site_id=:site
            """;

    public Reconciliation.Run start(StockSite site, TransferActor actor) {
        sites.requireManager(site, actor);
        return execute(site, actor.accountId(), true);
    }

    public Reconciliation.Run scheduled(StockSite site) {
        return execute(site, null, true);
    }

    private Reconciliation.Run execute(StockSite site, UUID actor, boolean recover) {
        var run = UUID.randomUUID();
        db.update("""
                INSERT INTO inventory.reconciliation_run(id,site_type,site_id,requested_by,status)
                VALUES (:run,:siteType,:site,:actor,'RUNNING')
                """,
                new MapSqlParameterSource("run", run)
                        .addValue("siteType", site.type().name())
                        .addValue("site", site.id())
                        .addValue("actor", actor));
        var differences = inspection.inspect(site, recover);
        for (var diff : differences) {
            var id = db.queryForObject("""
                    INSERT INTO inventory.reconciliation_issue(id,site_type,site_id,category,resource_id,severity,status)
                    VALUES (:issue,:siteType,:site,:category,:resource,:severity,'OPEN')
                    ON CONFLICT (site_type,site_id,category,resource_id) WHERE status='OPEN'
                    DO UPDATE SET severity=excluded.severity RETURNING id
                    """,
                    new MapSqlParameterSource("issue", UUID.randomUUID())
                            .addValue("siteType", site.type().name())
                            .addValue("site", site.id())
                            .addValue("category", diff.category())
                            .addValue("resource", diff.resourceId())
                            .addValue("severity", diff.category().startsWith("MISSING_") ? "WARNING" : "ERROR"), UUID.class);
            observe(id, run, "DETECTED", diff.expectedValue(), diff.actualValue(), actor, null);
            if (recover && diff.category().startsWith("MISSING_")) {
                observe(id, run, "RECOVERY", null, null, actor, "Requested immutable source replay");
            }
        }
        db.update("""
                UPDATE inventory.reconciliation_run SET completed_at=clock_timestamp(),status='COMPLETED',issue_count=:issueCount
                WHERE id=:run
                """,
                new MapSqlParameterSource("issueCount", differences.size())
                        .addValue("run", run));
        return run(site, run);
    }

    private void observe(UUID issue, UUID run, String action, BigDecimal expected, BigDecimal actual,
                         UUID actor, String reason) {
        db.update("""
                INSERT INTO inventory.reconciliation_history(id,issue_id,run_id,action,expected_value,actual_value,actor,reason)
                VALUES (:historyId,:issue,:run,:action,:expected,:actual,:actor,:reason)
                """,
                new MapSqlParameterSource("historyId", UUID.randomUUID())
                        .addValue("issue", issue)
                        .addValue("run", run)
                        .addValue("action", action)
                        .addValue("expected", expected)
                        .addValue("actual", actual)
                        .addValue("actor", actor)
                        .addValue("reason", reason));
    }

    public List<Reconciliation.Run> list(StockSite site, TransferActor actor, int page) {
        sites.requireManager(site, actor);
        if (page < 0) {
            throw new TransferException(TransferError.TRANSFER_PAGE_INVALID);
        }
        return db.query(RUNS + " ORDER BY started_at DESC,id LIMIT 100 OFFSET :offset",
                new MapSqlParameterSource("siteType", site.type().name())
                        .addValue("site", site.id())
                        .addValue("offset", page * 100L),
                new DataClassRowMapper<>(Reconciliation.Run.class));
    }

    public Reconciliation.Run get(StockSite site, TransferActor actor, UUID id) {
        sites.requireManager(site, actor);
        return run(site, id);
    }

    private Reconciliation.Run run(StockSite site, UUID id) {
        return DataAccessUtils.optionalResult(db.query(RUNS + " AND id=:id",
                new MapSqlParameterSource("siteType", site.type().name())
                        .addValue("site", site.id())
                        .addValue("id", id),
                new DataClassRowMapper<>(Reconciliation.Run.class))).orElseThrow(ReconciliationService::invalid);
    }

    public List<Reconciliation.Issue> issues(StockSite site, TransferActor actor, UUID id) {
        get(site, actor, id);
        return db.query("""
                SELECT i.id,i.category,i.resource_id,i.severity,i.status,h.expected_value,h.actual_value,i.resolution
                FROM inventory.reconciliation_history h JOIN inventory.reconciliation_issue i ON i.id=h.issue_id
                WHERE h.run_id=:id AND h.action='DETECTED' ORDER BY i.category,i.id
                """,
                new MapSqlParameterSource("id", id),
                new DataClassRowMapper<>(Reconciliation.Issue.class));
    }

    public Reconciliation.Run check(StockSite site, TransferActor actor, UUID id, StockAudit.Decision decision) {
        sites.requireManager(site, actor);
        var open = DataAccessUtils.optionalResult(db.queryForList("""
                SELECT id FROM inventory.reconciliation_issue
                WHERE site_type=:siteType AND site_id=:site AND id=:id AND status='OPEN' FOR UPDATE
                """,
                new MapSqlParameterSource("siteType", site.type().name())
                        .addValue("site", site.id())
                        .addValue("id", id), UUID.class));
        if (open.isEmpty()) {
            throw invalid();
        }
        var run = execute(site, actor.accountId(), decision == null);
        var present = db.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM inventory.reconciliation_history WHERE issue_id=:id AND run_id=:run)
                """,
                new MapSqlParameterSource("id", id)
                        .addValue("run", run.id()), Boolean.class);
        if (decision == null) {
            observe(id, run.id(), "RECHECKED", null, null, actor.accountId(), present ? "Mismatch persists" : "Clear");
        } else {
            if (present) {
                throw new TransferException(TransferError.STOCK_CONFLICT);
            }
            db.update("""
                    UPDATE inventory.reconciliation_issue SET status='RESOLVED',resolved_at=clock_timestamp(),
                        resolved_by=:actor,resolution=:reason WHERE id=:id
                    """,
                    new MapSqlParameterSource("actor", actor.accountId())
                            .addValue("reason", decision.reason())
                            .addValue("id", id));
            observe(id, run.id(), "RESOLVED", null, null, actor.accountId(), decision.reason());
        }
        return run;
    }

    private static TransferException invalid() {
        return new TransferException(TransferError.STOCK_INVALID);
    }
}
