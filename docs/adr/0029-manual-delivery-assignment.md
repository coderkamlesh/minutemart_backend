# 0029 — Manual delivery assignment

Accepted 2026-12-16. Phase 6.3, V62.

## Contract

ADMIN only: `/api/v1/stores/{storeId}/packages/{packageId}/assignment`.

- PUT accepts `{"partnerId":"<uuid>","operationId":"<uuid>"}` for initial
  assignment (version 0). Use the partner registration ID, not the account ID.
  To reassign, send a different partner ID, a new operation ID and the current
  numeric `expectedVersion`. Each change increments version and issues a new
  assignment ID. A partner may hold several packages.
- GET returns the current receipt. Both operations return HTTP 200 with
  assignmentId, packageId, partnerId, operationId, assignedBy, assignedAt and
  version in the standard response envelope.
- Missing ADMIN claim: 403. Missing or foreign intake, or GET before assignment:
  404. Stale or missing version on reassignment, unexpected initial version,
  unchanged partner, ineligible partner, unavailable package or conflicting
  operation ID: 409.

## Consistency and recovery

Lock the scoped intake row before looking up a globally unique operation ID.
An exact retry by the same actor returns the immutable original receipt even
after reassignment. Compare the original expected version (absent for version
zero, otherwise the previous version). Changed requests cannot reuse the ID.
Use GET to resolve current authority after a lost response.

For new decisions, lock the identity account before checking current partner
status. Require an active account, an ACTIVE registration at this store and
a matching STORE custody snapshot from fulfillment. A single SQL statement
inserts the history receipt and replaces the current row only if insertion
succeeded. A conflicting operation on a different package cannot overwrite it.
Delivery writes only its own tables.

Assignment leaves custody at the store. Suspension preserves the record.
Future pickup must serialize with reassignment and recheck the current
assignment ID, account, registration, store and custody. Historical receipts
cannot authorize pickup. No customer address or delivery proof is exposed.
