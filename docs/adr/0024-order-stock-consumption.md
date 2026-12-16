# 0024 — Atomic order stock removal and bin capacity

Accepted 2026-12-16. V58. The user approved a narrow cross-module transaction
for inventory consumption and store bin occupancy in the single PostgreSQL database.

## Contract

POST /api/v1/stores/{storeId}/pick-tasks/{taskId}/remove accepts a non-null
operationId (UUID). It records the keeper's explicit physical removal action.
A scan does not post stock. Only the active assigned store keeper can submit
a fully SCANNED task before its deadline. Persist POSTING with the original
operation ID and authorized store role in a fulfillment-only transaction.
Do not persist a token. Replays must use the original operation ID.

The response contains taskId and status. REMOVED returns 200, POSTING returns
202 while uncertain. Wrong scope returns 403/404 and a conflicting operation,
unsafe state or required review returns 409. Retry the same ID after a timeout;
do not take additional packs. Physical custody remains at the store.

## Atomic boundary

Inventory locks the scoped reservation and compares the complete allocation
quantity map to the immutable scans. If already CONSUMED, verify task, operation
and actor and return the prior outcome before applying time or eligibility gates.
Otherwise require CONFIRMED and a live pick deadline. Recheck the persisted role
against current keeper assignment and account activity through StoreStockApi.
Revalidate allocations, expiry and storage eligibility before posting.

Lock balances in stock ID order. Deduct the same packs from on-hand and reserved,
record one ORDER_OUT movement per ORDER_ALLOCATION, and decrease the owning store
bin's occupied volume by batch pack volume times quantity through StoreStockApi.adjust.
The store site lock and current storage eligibility check cover the bin adjustment.
Record CONSUMED and a versioned history row. Stock, ledger, hold and capacity
commit together. Failure on any bin rolls everything back; no asynchronous
capacity compensation or cross-module table access is required. The cost is
holding store and inventory locks together for the duration of posting.

## Recovery

Fulfillment records REMOVED only after a successful inventory commit. On lost
responses the worker replays the durable command after 30 seconds. POSTING is
excluded from automatic expiry so that an earlier commit can be recognized even
after the deadline. An unposted expired command or definitive rejection enters
REVIEW_REQUIRED. No later release, second deduction or additional scan can mutate
a consumed hold. Reconciliation checks movement identity and quantity as well as
ledger balance, reserved packs and occupancy.

Manager review, packing, PackageReady, pickup and inspected returns are separate
decisions. Never undo consumed stock by releasing the hold.
