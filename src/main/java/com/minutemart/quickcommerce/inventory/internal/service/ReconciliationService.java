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
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class ReconciliationService {
    private final StockSites sites;
    private final InventoryInspection inspection;
    private final JdbcClient db;

    private static final String RUNS = """
            SELECT id,status,issue_count,started_at,completed_at FROM inventory.reconciliation_run
            WHERE site_type=? AND site_id=?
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
        db.sql("""
                INSERT INTO inventory.reconciliation_run(id,site_type,site_id,requested_by,status)
                VALUES (?,?,?,?,'RUNNING')
                """).params(run, site.type().name(), site.id(), actor).update();
        var differences = inspection.inspect(site, recover);
        for (var diff : differences) {
            var id = db.sql("""
                    INSERT INTO inventory.reconciliation_issue(id,site_type,site_id,category,resource_id,severity,status)
                    VALUES (?,?,?,?,?,?,'OPEN')
                    ON CONFLICT (site_type,site_id,category,resource_id) WHERE status='OPEN'
                    DO UPDATE SET severity=excluded.severity RETURNING id
                    """).params(UUID.randomUUID(), site.type().name(), site.id(), diff.category(), diff.resourceId(),
                    diff.category().startsWith("MISSING_") ? "WARNING" : "ERROR").query(UUID.class).single();
            observe(id, run, "DETECTED", diff.expectedValue(), diff.actualValue(), actor, null);
            if (recover && diff.category().startsWith("MISSING_")) {
                observe(id, run, "RECOVERY", null, null, actor, "Requested immutable source replay");
            }
        }
        db.sql("""
                UPDATE inventory.reconciliation_run SET completed_at=clock_timestamp(),status='COMPLETED',issue_count=?
                WHERE id=?
                """).params(differences.size(), run).update();
        return run(site, run);
    }

    private void observe(UUID issue, UUID run, String action, BigDecimal expected, BigDecimal actual,
                         UUID actor, String reason) {
        db.sql("""
                INSERT INTO inventory.reconciliation_history(id,issue_id,run_id,action,expected_value,actual_value,actor,reason)
                VALUES (?,?,?,?,?,?,?,?)
                """).params(UUID.randomUUID(), issue, run, action, expected, actual, actor, reason).update();
    }

    public List<Reconciliation.Run> list(StockSite site, TransferActor actor, int page) {
        sites.requireManager(site, actor);
        if (page < 0) {
            throw new TransferException(TransferError.TRANSFER_PAGE_INVALID);
        }
        return db.sql(RUNS + " ORDER BY started_at DESC,id LIMIT 100 OFFSET ?")
                .params(site.type().name(), site.id(), page * 100L).query(Reconciliation.Run.class).list();
    }

    public Reconciliation.Run get(StockSite site, TransferActor actor, UUID id) {
        sites.requireManager(site, actor);
        return run(site, id);
    }

    private Reconciliation.Run run(StockSite site, UUID id) {
        return db.sql(RUNS + " AND id=?").params(site.type().name(), site.id(), id)
                .query(Reconciliation.Run.class).optional().orElseThrow(ReconciliationService::invalid);
    }

    public List<Reconciliation.Issue> issues(StockSite site, TransferActor actor, UUID id) {
        get(site, actor, id);
        return db.sql("""
                SELECT i.id,i.category,i.resource_id,i.severity,i.status,h.expected_value,h.actual_value,i.resolution
                FROM inventory.reconciliation_history h JOIN inventory.reconciliation_issue i ON i.id=h.issue_id
                WHERE h.run_id=? AND h.action='DETECTED' ORDER BY i.category,i.id
                """).param(id).query(Reconciliation.Issue.class).list();
    }

    public Reconciliation.Run check(StockSite site, TransferActor actor, UUID id, StockAudit.Decision decision) {
        sites.requireManager(site, actor);
        var open = db.sql("""
                SELECT id FROM inventory.reconciliation_issue
                WHERE site_type=? AND site_id=? AND id=? AND status='OPEN' FOR UPDATE
                """).params(site.type().name(), site.id(), id).query(UUID.class).optional();
        if (open.isEmpty()) {
            throw invalid();
        }
        var run = execute(site, actor.accountId(), decision == null);
        var present = db.sql("""
                SELECT EXISTS(SELECT 1 FROM inventory.reconciliation_history WHERE issue_id=? AND run_id=?)
                """).params(id, run.id()).query(Boolean.class).single();
        if (decision == null) {
            observe(id, run.id(), "RECHECKED", null, null, actor.accountId(), present ? "Mismatch persists" : "Clear");
        } else {
            if (present) {
                throw new TransferException(TransferError.STOCK_CONFLICT);
            }
            db.sql("""
                    UPDATE inventory.reconciliation_issue SET status='RESOLVED',resolved_at=clock_timestamp(),
                        resolved_by=?,resolution=? WHERE id=?
                    """).params(actor.accountId(), decision.reason(), id).update();
            observe(id, run.id(), "RESOLVED", null, null, actor.accountId(), decision.reason());
        }
        return run;
    }

    private static TransferException invalid() {
        return new TransferException(TransferError.STOCK_INVALID);
    }
}
