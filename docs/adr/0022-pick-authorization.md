# 0022 — Pick task authorization

Accepted 2026-12-16. Phase 6.1 first slice, migration V56.

## Authority

Fulfillment owns one task per order and reservation. Order owns the immutable
confirmation, store, reservation, pick deadline and the winning task/account pair.
The existing customer cancellation cutoff is unchanged. Under a row lock, order
grants only a matching CONFIRMED order before confirmation time plus 15 minutes.
A replay of the same pair returns the original grant. A grant does not authorize
stock movement after the deadline.

## Intake and recovery

OrderConfirmed triggers a scoped lookup of current confirmation facts; stale or
mismatched events cannot create a task. A scheduled scan reads at most 100 confirmed
orders every 30 seconds using the last UUID as cursor. Restart or an empty page
starts another sweep. This covers orders confirmed before the listener existed.
Unique constraints settle event/backfill races. Failed listener deliveries are
eligible for resubmission after five minutes. A failed page retains its cursor.

GET /api/v1/stores/{storeId}/pick-tasks?page=0 returns up to 50 tasks per page,
newest deadlines first. POST /api/v1/stores/{storeId}/pick-tasks/{taskId}/claim
returns taskId, orderId, status and deadline. Both require an authenticated active
STORE_STAFF account assigned as STORE_KEEPER at the active store. Denied access
returns 403; a task outside an authorized store returns 404.

Commit CLAIMING and the assigned account before calling order. Other claimants
receive 409. Resume an uncertain claim (202) with the same persisted task and
account after 30 seconds. The worker completes only the original assignment.
A successful claim returns 200. A rejected claim or elapsed deadline freezes
the task in REVIEW_REQUIRED, including previously claimed tasks. Never release,
consume, reassign or refund automatically in this slice.

## Deferred

Recheck staff authorization and confirmed allocation eligibility before handling
any stock. Allocation visibility, scans and shortage investigations are the next
6.1 slice. No substitutions or partial fulfillment. Physical posting and store
bin capacity require a separate decision before 6.2. Paid checkout, real process
restart evidence, provider tests and fresh/upgrade migration evidence remain open.
