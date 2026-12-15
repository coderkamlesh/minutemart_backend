# ADR 0007 — Approved replenishment handover

## Decision

Store owns demand; Inventory owns transfers and stock. Inventory consumes store::events and calls store::api and warehouse::api for eligibility and scoped access. Store and Warehouse have no dependency on Inventory. The review transaction publishes one ReplenishmentRequestApprovedEvent on APPROVED or PARTIALLY_APPROVED. Other states do not publish. A failed publication rolls back the review and history.

The event represents an authorization to transfer, not a physical movement. It carries the request ID, version and number, original warehouse and store IDs, priority, reviewer and review time, plus only positive approved lines in saved line order. Each line carries its permanent request item ID, line number, SKU ID, storage type, requested packs and approved packs. Priority and storage type use stable names, not module-internal enum types. Do not expose review comments, actor tokens or JPA objects. Preserve the source even after store reassignment.

## Historical recovery

V36 already persists immutable final decisions and line identities. They are the replay source. Spring Modulith records delivery for transactional listeners present at publication time. Until the Inventory listener ships there is no Inventory registration to retry. Do not mark an approval delivered merely because publication returned. Do not introduce another outbox, a stub listener or a delivery flag on the versioned request.

Phase 3.20 adds the Inventory listener and Store-side ReplenishmentBackfill. Each application startup scans approved IDs in ascending UUID order, up to 100 per minute. Each request is replayed in a separate transaction. A publication failure is logged and causes another pass after the cursor reaches the end. Live approvals and concurrent scans are safe because the consumer compares stable request and line identities. After a rolling upgrade ensure a scan starts with all producers upgraded. Investigate recurring failures by ID; never rebuild an authorization from live assortment or current warehouse data. See [ADR 0008](0008-stock-transfer-posting.md).

## Inventory integration requirements

- Register a persistent application module listener and reconcile in an Inventory-local transaction. Uniquely key the transfer by replenishment request ID and its demand lines by request item ID. Serialize concurrent creation using database uniqueness. One demand line may allocate across multiple batches or bins; the sum must not exceed its approved pack count.
- On replay compare the saved immutable authorization, including version, source, destination, SKU and line quantities. An identical delivery is a no-op even after dispatch or receipt. A conflicting delivery fails and requires investigation. Never reset progress on replay.
- Apply the existing five-minute incomplete-publication retry policy, scoped to this event. For missing registrations or historical approvals use the Store replay path. Reconcile approved IDs and line totals with Inventory transfer references through module-owned reports. Investigate mismatches by request and line ID, correct the cause and replay. Never compensate for delayed delivery by posting stock manually.
- Revalidate operational eligibility, source availability and destination compatibility at allocation. Keep shortages visible. Preserve lot cost, volume and expiry per [ADR 0006](0006-warehouse-inventory-handover.md). Approval alone must not change a balance.

## Verification

Exercise full, partial and rejected reviews, rollback, concurrent cancellation, repeated review and historical replay. With the consumer installed, verify duplicate and out-of-order delivery, overlapping backfill, conflicting replay, crash recovery and exactly one transfer per request. Compare saved positive line IDs and approved quantities; zero lines must never allocate.
