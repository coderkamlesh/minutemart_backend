# Phase 3.25–3.27 — Inventory operations

[Roadmap](README.md) · [Transfers and putaway](phase-3-transfers.md)

Implemented, tests pass (full `mvn test`, 2026-12-15). Use authenticated requests with the current site assignment and role. ADMIN alone is insufficient. Scope all routes below to `/api/v1/warehouses/{siteId}` or `/api/v1/stores/{siteId}`, except suggestions (Store only). Page is zero-based, 100 records. Quantities are whole catalog packs. Volume is cubic metres.

## 3.25 — Counts and adjustments (V44)

[ADR 0010](../adr/0010-stock-counts.md). MANAGER and STORE_KEEPER can GET /stock-counts and /stock-adjustments, /{id} and /{id}/history under each. Creation returns a versioned header. Send ?version=... on PUT and PATCH.

1. STORE_KEEPER: POST /stock-counts with `{"idempotencyKey":"cycle-12","binId":"<uuid>"}`. Omit binId for the entire location. PATCH /stock-counts/{id}/start; GET details for stock IDs, SKU, batch, bin and expected quantities.
2. PUT /stock-counts/{id}/items with `{"lines":[{"stockId":"<uuid>","quantity":0}]}`. Supply 1–500 different balances per call. Record every line before PATCH /stock-counts/{id}/submit. A stale snapshot requires cancellation or rejection and a new count.
3. STORE_KEEPER: POST /stock-adjustments with `{"idempotencyKey":"damage-8","stockId":"<uuid>","quantityDelta":-2,"reasonType":"DAMAGE","reason":"Broken seal"}`. DAMAGE, WASTAGE and EXPIRY are negative; STOCK_CORRECTION accepts either sign. COUNT_VARIANCE is reserved for approved counts. Unknown lots require investigation.
4. MANAGER: PATCH /{id}/approve or /{id}/reject under the respective collection. The maker can PATCH /{id}/cancel before approval. Reject and cancel require `{"reason":"<explanation>"}`. Approval posts signed movements with positive quantities and original pack volume. Inspect updated details and history.

## 3.26 — Suggestions (V45)

[ADR 0011](../adr/0011-replenishment-suggestions.md). Store MANAGER: GET /replenishment-suggestions and /{id}. POST /refresh re-evaluates the store. Scheduled every 15 minutes. PATCH /{id}/dismiss?version=... suppresses unchanged demand. POST /convert with `{"selections":[{"id":"<uuid>","version":0}]}` to create one NORMAL draft for 1–500 suggestions. Retry the same selection after a lost response. Submit and review via [Store requests](phase-3-store.md); the suggest: key prefix is reserved.

Available 10 + valid incoming 15 at reorder 30 and maximum 100 yields 75. Never add an accepted pack to both incoming and on-hand. Pending manual or unallocated demand suppresses duplicate suggestions.

## 3.27 — Reservations and reconciliation (V46–V47)

[ADR 0012](../adr/0012-order-reservations.md). Only the named inventory API exposes reservation commands. Reserve by order, store, key and distinct SKU lines. Confirm or release by order ID and reservation ID. The caller must check returned status, including EXPIRED. Lookup enforces expiry. Confirmed holds remain reserved until explicit release or future fulfillment.

[ADR 0013](../adr/0013-inventory-reconciliation.md). Site MANAGER: POST /inventory-reconciliations to run; GET the collection, /{id} and /{id}/issues. Compare expected and actual values. POST /inventory-reconciliation-issues/{id}/recheck after recovery. PATCH /inventory-reconciliation-issues/{id}/resolve with a reason only when clear. Automatic runs start at 03:00 Asia/Kolkata. Check logs for failed site transactions. A replay request does not acknowledge listener success.

## Operational limits

- A count covers known stock rows. Record unidentified lots through the owning receipt investigation; a correction cannot invent supplier, expiry or cost. Count scopes with no recorded balances cannot start.
- Expiry and handover processing are asynchronous. A warehouse handover, transfer approval or capacity release may still be pending during a scan. Recheck findings after delivery before approving a correction.
- Scheduled scans page site IDs. Each site reconciliation reads that site's historical source facts and can hold the site lock while comparing them. Measure large-site execution time and lock contention before rollout.
- Confirmed customer holds require an explicit release until physical fulfillment is implemented. No customer checkout endpoint is exposed here.

## Verification

`mvn test` passed on 2026-12-15.

- Apply V43–V47 to empty and V42 databases. Validate schemas, named interfaces, module cycles, startup, scheduled jobs and authorization.
- Exercise split placement, exact capacity, expired staging, simultaneous placement, duplicate/conflicting replay and multi-line rollback.
- Exercise count scope overlap, zero versus missing, concurrent balance changes and stale review. Check separate maker/reviewer, duplicate approvals, capacity and blocked disposal.
- Exercise threshold equality, unpublished approvals, shortage reopening, partial allocation, dismissal, overlapping refresh, conversion retry and stale/manual demand.
- Race last-unit and multi-line reservations, duplicate order commands, release versus confirmation, expiry at midnight and confirmed hold retention.
- Reconcile warehouse purchase through dispatch, receipt, placement, correction and reservation. Delay handovers and capacity events, replay after restart, inspect stable issues and verify clean resolution. No unexplained ledger drift or double posting.
