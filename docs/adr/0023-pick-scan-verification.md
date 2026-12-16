# 0023 — Verify reserved packs before physical posting

Accepted 2026-12-16 for Phase 6.1, V57. The store keeper must be active, assigned
to this store and the recorded claimant. Use the authenticated account. Inventory
owns allocation eligibility; fulfillment owns the operation log and scan progress.

## Operations

Under /api/v1/stores/{storeId}/pick-tasks/{taskId}:

- GET /allocations returns taskId, status and allocations with allocationId, skuId,
  batchId, batchNumber, binId, expiryDate, reservedPacks, scannedPacks and eligible.
- POST /scans accepts operationId, allocationId, skuId, batchId, binId and quantity.
- POST /shortages accepts operationId, allocationId, missingPacks and reason
  (1–500 characters). Missing packs must fit within that allocation's unscanned balance.
- Both writes return taskId, status, scannedPacks and remainingPacks. Totals are
  task-wide and missing packs remain unverified. Replaying the same operation
  returns its stored receipt, even after later progress. Fetch allocations for the
  current state. A changed payload or conflicting scan returns 409. A different
  keeper receives 403. A task outside the authorized store returns 404.

## Safety and consistency

Serialize operations on the task row and enforce a unique operation ID per task.
A replay checks the actor and payload before returning the original receipt. For
fresh work, load the matching confirmed hold through inventory's API, retain
inventory read locks for the transaction, and recheck quantity, active storage,
bin, batch and expiry. A dated batch is eligible through its expiry date in
Asia/Kolkata. A wrong SKU, lot, bin, allocation or excess quantity cannot advance
progress. A missing or ineligible allocation set or deadline breach freezes the
task for review. A failed safety check commits the freeze before returning 409.

All allocations must be verified to enter SCANNED. The existing task deadline
continues to apply. A shortage records a separate operation and immediately
freezes further verification. Preserve previous scans; never substitute stock,
reduce the order, automatically release the hold or issue a refund. Verification
does not change on-hand, reserved, blocked or bin occupancy quantities.

## Before physical movement

Define manager review, staged-pack reconciliation, quarantine/count resolution,
stock consumption, bin capacity compensation and custody in the next decision.
Revalidate the confirmed allocations at posting time. A scan alone does not
authorize removal, packing, dispatch or delivery.
