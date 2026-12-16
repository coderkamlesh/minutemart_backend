# 0031 — Delivery progress and customer proof

Accepted 2026-12-16. Phase 6.3, V64.

## Lifecycle and scope

Delivery owns trip progress. A matching fulfillment pickup receipt is required
for the current assignment, store, package and partner. PICKED_UP is derived
from that receipt. Starting creates one trip. A started trip is IN_TRANSIT
until delivered_at is set, then DELIVERED. This slice leaves the order status
and fulfillment pickup receipt unchanged. No GPS, failure, return or refund
processing is included.

## Partner contract

Base: `/api/v1/delivery/me/assignments/{assignmentId}`. Only the assigned
account with DELIVERY_PARTNER, active account and ACTIVE registration may
use these operations. Keep the assignment ID from pickup.

- GET `/trip` returns assignmentId, progress and destination. The order module
  supplies the saved checkout address only for a confirmed, pick-claimed
  order at that store. Fetch it only while IN_TRANSIT. Hide it before start
  and after completion. Exclude recipient name and phone.
- POST `/start` accepts `{"operationId":"<uuid>"}` after pickup.
- POST `/complete` accepts `{"operationId":"<uuid>","proof":"<scanned token>"}`.
  Use a different operation ID for each new action. Mutations return
  operationId, assignmentId, status and occurredAt without destination data.

## Customer contract

Base: `/api/v1/customer/orders/{orderId}`. Require CUSTOMER and resolve the
authenticated account to an active customer who owns this order.

- GET `/delivery` returns orderId, status, pickedUpAt, startedAt and deliveredAt.
  Before pickup, no trip exists. Progress contains no QR token.
- POST `/delivery-proof` returns orderId, proof and expiresAt while IN_TRANSIT.
  The customer account must differ from the assigned partner account.
  Display the raw proof as a QR code in the client. Keep it out of logs,
  URLs and analytics. Only present it to the partner at handoff.

All five operations return 200 in the standard response envelope with private
no-store caching. Invalid role, suspension or invalid proof: 403. Inaccessible
trip or missing pickup: 404. Invalid transition or operation conflict: 409.

## Consistency and retries

Lock the delivery intake row for the decision. Partner requests also lock
the identity account before rechecking registration. Only delivery writes
data. Use a fresh random UUID token, persist its SHA-256 digest and expire
it after five minutes. Reissue invalidates the old token. Completion clears
the live proof and stores its digest in the immutable operation receipt for
request comparison. Never persist the raw token or duplicate the address.

Retry an uncertain response with the same operation ID and exact payload.
A committed receipt may replay after delivery. A changed request or an ID
used elsewhere conflicts. The operation insert and trip change share one
transaction. The package/outcome constraint prevents duplicate transitions.

## Verification

Verify a fresh V64 installation, V63 upgrade, module boundaries, token
rotation and expiry, competing completions and retries across restart.
Exercise a real customer and partner through pickup, start and delivery.
Order timeline synchronization and failed delivery policy remain separate.
