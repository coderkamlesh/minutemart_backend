# 0032 — Failed delivery attempts and return routing

Accepted 2026-12-16. Phase 6.3, V65.

## Partner contract

Base: `/api/v1/delivery/me/assignments/{assignmentId}`. Both POST operations
require the currently assigned active partner, the DELIVERY_PARTNER claim
and the matching pickup receipt. Use a fresh UUID per action. Return the
saved receipt on HTTP 200: operationId, assignmentId, status, occurredAt,
attemptNumber and reason (present for failures).

- POST `/fail` accepts `{"operationId":"<uuid>","reason":"CUSTOMER_UNAVAILABLE"}`.
  Allowed reasons: CUSTOMER_UNAVAILABLE, ADDRESS_UNREACHABLE, CUSTOMER_REFUSED.
  Only IN_TRANSIT can fail. The first two reasons allow one retry on attempt 1.
  CUSTOMER_REFUSED or any failure on attempt 2 enters RETURN_PENDING.
- POST `/retry` accepts `{"operationId":"<uuid>"}`. Only RETRY_PENDING can
  resume IN_TRANSIT, on attempt 2 with the same partner. No automatic retry
  or waiting period applies. startedAt remains the first departure time.
  The retry receipt carries the new attempt's start time.

GET trip progress and customer delivery progress expose attemptNumber
(0 before start, 1 on start, 2 on retry). A failure immediately invalidates
the customer proof. Only IN_TRANSIT allows proof issuance, delivery completion
or destination access. Retry requires a fresh customer proof. The partner
trip exposes returnStoreId only in RETURN_PENDING, using the original store.

## Persistence and recovery

V65 derives status from delivered_at for existing trips and labels V64
operations START or COMPLETE on attempt 1. The intake lock serializes
decisions. Trip state and its immutable receipt commit together. The database
allows one resolution (FAIL or COMPLETE) per package and attempt.

A retry of the same operation ID, package, actor, action and payload returns
its original receipt even after the trip progresses. Changed requests and
invalid transitions return 409. Reuse the original operation ID after an
uncertain response; a new ID represents a new decision on the current attempt.

Partner-reported refusal starts return routing without manager review.
Custody remains with the partner until a separate store receipt. No refund,
restock or order status change occurs here. V66 must decide receiving,
inspection and refund eligibility before completing a return.

Verify fresh V65 and a V64 upgrade including live proofs and historical
receipts, competing failure and completion, restart replay, role checks and
both routes into RETURN_PENDING.
