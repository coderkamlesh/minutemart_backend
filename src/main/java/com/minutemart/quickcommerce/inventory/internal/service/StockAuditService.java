package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.dto.StockAudit;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferActor;
import com.minutemart.quickcommerce.inventory.internal.enums.AdjustmentReason;
import com.minutemart.quickcommerce.inventory.internal.enums.AuditKind;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferError;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import com.minutemart.quickcommerce.inventory.internal.repository.StockAuditRepository;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class StockAuditService {
    private final StockSites sites;
    private final StockAuditRepository audits;
    private final PhysicalCounts counts;
    private final StockCorrections corrections;
    private final NamedParameterJdbcTemplate db;

    public List<StockAudit.Header> list(StockSite site, TransferActor actor, AuditKind kind, int page) {
        return audits.list(kind, sites.read(site, actor), page);
    }

    public StockAudit.Detail detail(StockSite site, TransferActor actor, AuditKind kind, UUID id) {
        var header = audits.get(kind, sites.read(site, actor), id);
        return new StockAudit.Detail(header, kind == AuditKind.COUNT ? audits.items(id) : List.of(), audits.changes(kind, id));
    }

    public List<StockAudit.History> history(StockSite site, TransferActor actor, AuditKind kind, UUID id) {
        audits.get(kind, sites.read(site, actor), id);
        return audits.history(kind, id);
    }

    public StockAudit.Header count(StockSite site, TransferActor actor, StockAudit.Count input) {
        var location = sites.keeper(site, actor);
        var hash = TransferRequestHash.digest(String.valueOf(input.binId()));
        var id = audits.replay(AuditKind.COUNT, location, input.idempotencyKey(), hash).orElseGet(() -> {
            var created = UUID.randomUUID();
            if (input.binId() != null && !sites.occupancy(site).containsKey(input.binId())) {
                throw new TransferException(TransferError.STOCK_INVALID);
            }
            db.update("""
                    INSERT INTO inventory.stock_count(id,stock_location_id,status,idempotency_key,request_hash,requested_by,bin_id)
                    VALUES (:id,:location,'DRAFT',:key,:hash,:actor,:bin)
                    """,
                    new MapSqlParameterSource("id", created)
                            .addValue("location", location)
                            .addValue("key", input.idempotencyKey())
                            .addValue("hash", hash)
                            .addValue("actor", actor.accountId())
                            .addValue("bin", input.binId()));
            audits.log(AuditKind.COUNT, created, 0, null, "DRAFT", "create", actor.accountId(), null);
            return created;
        });
        return audits.get(AuditKind.COUNT, location, id);
    }

    public StockAudit.Header adjust(StockSite site, TransferActor actor, StockAudit.Adjustment input) {
        var location = sites.keeper(site, actor);
        if (input.reasonType() == AdjustmentReason.COUNT_VARIANCE || input.idempotencyKey().startsWith("count:")) {
            throw new TransferException(TransferError.STOCK_INVALID);
        }
        var hash = TransferRequestHash.digest(input.toString());
        var id = audits.replay(AuditKind.ADJUSTMENT, location, input.idempotencyKey(), hash)
                .orElseGet(() -> corrections.request(location, actor.accountId(), input, hash, null));
        return audits.get(AuditKind.ADJUSTMENT, location, id);
    }

    private StockAudit.Header current(AuditKind kind, UUID location, UUID id, long version) {
        var header = audits.get(kind, location, id);
        if (header.version() != version) {
            throw new TransferException(TransferError.STOCK_CONFLICT);
        }
        return header;
    }

    public StockAudit.Header record(StockSite site, TransferActor actor, UUID id, long version, StockAudit.Readings input) {
        var location = sites.keeper(site, actor);
        var header = current(AuditKind.COUNT, location, id, version);
        if (!header.status().equals("IN_PROGRESS") || !actor.accountId().equals(header.requestedBy())) {
            throw new TransferException(TransferError.STOCK_INVALID);
        }
        counts.record(id, actor.accountId(), input);
        audits.advance(AuditKind.COUNT, header, header.status(), "record", actor.accountId(), null);
        return audits.get(AuditKind.COUNT, location, id);
    }

    public StockAudit.Header transition(StockSite site, TransferActor actor, AuditKind kind, UUID id, long version,
                                        String action, StockAudit.Decision decision) {
        boolean review = action.equals("approve") || action.equals("reject");
        var location = review ? sites.manager(site, actor) : sites.keeper(site, actor);
        var header = current(kind, location, id, version);
        String next = next(header, actor.accountId(), action, decision);
        switch (action) {
            case "start" -> counts.snapshot(id, location);
            case "submit" -> counts.check(id);
            case "approve" -> {
                if (kind == AuditKind.COUNT) {
                    counts.approve(site, location, header, actor.accountId());
                } else {
                    corrections.post(site, location, id, actor.accountId());
                }
                corrections.flushBalances();
            }
        }
        audits.advance(kind, header, next, action, actor.accountId(), decision == null ? null : decision.reason());
        return audits.get(kind, location, id);
    }

    static String next(StockAudit.Header header, UUID actor, String action, StockAudit.Decision decision) {
        boolean review = action.equals("approve") || action.equals("reject");
        if (review == actor.equals(header.requestedBy())) {
            throw new TransferException(TransferError.STOCK_REVIEW);
        }
        if ((action.equals("reject") || action.equals("cancel")) && decision == null) {
            throw new TransferException(TransferError.STOCK_INVALID);
        }
        return switch (header.status() + ":" + action) {
            case "DRAFT:start" -> "IN_PROGRESS";
            case "IN_PROGRESS:submit" -> "SUBMITTED";
            case "SUBMITTED:approve" -> "COMPLETED";
            case "PENDING_APPROVAL:approve" -> "APPROVED";
            case "PENDING_APPROVAL:reject", "SUBMITTED:reject" -> "REJECTED";
            case "DRAFT:cancel", "IN_PROGRESS:cancel", "SUBMITTED:cancel", "PENDING_APPROVAL:cancel" -> "CANCELLED";
            default -> throw new TransferException(TransferError.STOCK_INVALID);
        };
    }
}
