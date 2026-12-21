# 0028 — Store-scoped delivery partner eligibility

Accepted 2026-12-16. Phase 6.3, V61.

An administrator verifies an existing account manually before approval. The
store must exist. Approval and reactivation require an active account.
Delivery owns the registration, last actor, change time and version. One
account belongs to one store even during suspension. No documents, shifts,
store transfer, package assignment or pickup are included.

## ADMIN operations

Base: `/api/v1/stores/{storeId}/delivery-partners`. All operations require
an authenticated account with the ADMIN claim. Success returns HTTP 200
with the standard response envelope.

- PUT `/{accountId}` without a body creates an ACTIVE partner. A same-store
  replay returns current state, including suspension. Another store gets 409.
- PATCH `/{accountId}/status` accepts `{"status":"SUSPENDED","version":0}`
  or ACTIVE with the current version. Stale version returns 409. Repeating
  the current status at the current version leaves the record unchanged.
  A blocked account can still be suspended. Unknown or out-of-scope partner: 404.
- GET with page (default 0) and size (default 20, range 1–100) returns
  items in ascending ID order, page, size and total. Each item and mutation
  result includes id, storeId, accountId, status, changedBy, changedAt, version.

## Concurrency and role synchronization

Lock the account through identity before reading the registration. This
serializes competing approvals and status changes. A delivery transaction
writes only delivery data and publishes DeliveryPartnerChanged after flush.
The asynchronous listener takes the same account lock, reads the latest
registration and asks identity to reconcile only DELIVERY_PARTNER. Replays
and out-of-order events converge on current state. Retry incomplete partner
publications at least five minutes old every five minutes, following store
role recovery. An inactive account cannot receive a new grant.

Role changes require token refresh. Future partner operations must check
current account activity, ACTIVE registration, store scope and assignment
in addition to token claims. A stale token cannot establish eligibility.
