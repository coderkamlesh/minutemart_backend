# ADR 0008 — Transfer reservations, physical posting and reconciliation

## Decision

Inventory owns transfer demand, reservations, dispatch, shipment balances, receipts and discrepancies. It consumes Store approvals per [ADR 0007](0007-store-inventory-replenishment.md). Inventory uses store::api and warehouse::api to check access and physical eligibility. The owning module validates the live account, role claim, assignment and active site. Neither module depends on Inventory. Only Inventory data changes in a transfer transaction.

## Serialization and replay

- The immutable approval fixes the original source, destination and authorized lines. Reassignment does not silently reroute a shipment. First delivery locks the store and rechecks the unique request ID. A replay compares all original fields and saved ordered lines before returning. A conflict fails rather than rebuilding a progressed transfer.
- Existing writes lock the transfer before any site locks. When multiple scopes are needed, acquire store, warehouse, identity account, then stock. Stock balance changes use locked rows; the expiry scanner skips locked balances. One versioned history entry describes each state-changing action. Automatic reservation expiry has no human actor.
- Dispatch keys are unique per transfer; receipt keys per dispatch. Authenticate before returning a replay. Compare the ordered payload hash before checking the stale version so a lost response can be recovered. Unique allocation and movement references protect against duplicate posting.
- Allocate by earliest eligible expiry then batch and bin. Recheck free packs under lock. Preserve active claims across retries and never reserve more than the approved remainder. Expiry releases the affected reservation into blocked stock. A warehouse manager can retry pending allocation after replenishment or layout changes. Dispatch rechecks current eligibility and expiry. The batch FK preserves acquisition cost, currency, expiry and original pack volume.

## Physical custody and capacity

Reservation changes reserved packs only. Each dispatch line consumes its entire allocation, reduces on-hand and reserved packs together, and records one TRANSFER_OUT movement. There is no inventory location for transit. Dispatch quantity = physical receipt + outstanding transit + explicit shortage. Damaged packs are part of physical receipt, never additional stock.

Dispatch publishes the cumulative dispatched volume of each affected warehouse bin while the source is locked. Compute it from immutable dispatch lines, never live catalog dimensions. The persistent listener invokes warehouse::api in a separate transaction. Warehouse locks the root and applies only the positive difference above the bin's existing released-volume watermark. Older or duplicate totals cannot free capacity again. Delayed release conservatively overstates occupancy. Never reset the watermark or prune historical dispatch volumes without a migration preserving the baseline.

Incomplete approval and capacity publications are retried every five minutes once five minutes old. Investigate failures by transfer, dispatch and bin. Compare Inventory's cumulative volume to Warehouse's watermark through owner-specific diagnostics. A negative resulting occupancy fails the entire release. Repair data and retry the publication; do not manually decrement occupied space.

## Receipt boundary

A receiver can leave a partial delivery outstanding. Explicit damage and shortage create separate cases tied to the saved receipt line. Reopening a shortage returns its packs to transit; a new receipt is required. A loss or disposal decision documents a permanent variance. Neither resolution nor receipt increments store stock. Phase 3.24 must allocate accepted packs to compatible bins and post exactly once per physical placement, including when a receipt is split across bins.
