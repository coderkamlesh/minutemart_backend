# ADR 0006 — Warehouse to inventory handover

## Decision

Warehouse publishes one immutable GoodsPutAwayEvent per persisted putaway item in the completion transaction. It reads only warehouse-owned allocation, receipt and purchase snapshots. A missing snapshot aborts the whole handover. A matching idempotent POST returns the saved result without republishing.

Inventory depends on warehouse::events only for this workflow. The listener posts a positive movement and changes the physical balance in its own transaction. Warehouse completion can precede inventory visibility. No cross-schema query, foreign key, shared business transaction or delivery ordering is required.

## Identity and concurrency

The warehouse ID identifies the inventory location. A lot is identified by SKU, supplier, batch number, manufacture and expiry dates, INR cost and per-pack volume. Missing dates compare equal. Different acquisition costs or packaging remain distinct so downstream transfers can preserve valuation and release the correct occupied volume.

PostgreSQL uniqueness and conflict-safe inserts create missing locations, lots and stock rows. The listener locks the stock row for the location, batch and bin before checking the movement reference. A repeated PUTAWAY_ITEM reference is a no-op for the same balance and quantity. A conflicting replay fails. The movement's unique reference is the final safeguard; any failed insert rolls back the balance change.

Movement time and actor come from the allocation. Posting time is separate. Packs already expired at posting (Asia/Kolkata, inclusive expiry date) increase both on-hand and blocked quantities. This is a physical receipt, not a decision about checkout availability. Later expiry handling and reservations belong to the inventory phase.

## Recovery

V30 leaves old allocation publication timestamps null. Each minute warehouse selects up to five unmarked putaways, locks and rechecks each in a separate transaction, then publishes the same facts as live completion. Publication timestamps commit with the persistent event registrations. They do not acknowledge inventory processing. A failed transaction leaves its putaway eligible; inspect the logged putaway ID and repair invalid source data. A full page of failures is skipped temporarily to allow later work through.

Every five minutes inventory resubmits incomplete GoodsPutAwayEvent publications at least five minutes old. Investigate recurring failures by putaway item ID, verify the matching inventory movement, and repair the cause before retry. Never increment stock manually to compensate for a delayed event.
