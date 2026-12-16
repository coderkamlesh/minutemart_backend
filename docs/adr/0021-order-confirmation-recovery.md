# 0021 — Order confirmation, cancellation and reconciliation

Accepted 2026-12-16. V55 extends the order-owned state machine. Provider dispatch,
signed callback ingress, actual refund execution and operational endpoints are deferred.

## Decisions

- A customer may POST /api/v1/customer/orders/{id}/cancel while AWAITING_PAYMENT
  and before the inventory deadline. A repeated cancellation returns the current
  cancellation state. Return 202 for CANCELLING, 200 for CANCELLED, 409 after the
  cutoff, and 404 for a missing or foreign order. GET /api/v1/customer/orders/{id}/history
  returns orderId, refundStatus and a timeline of status and occurredAt. Historical
  timestamps missing before V55 are unknown; do not invent transition times.
- Persist the first confirmation or cancellation decision under the order row lock.
  No order transaction spans an inventory, payment or cart write. A 30-second
  claim with a unique token prevents stale workers overwriting a later decision.
  A payment capture or refund event invalidates the token and schedules a fresh read.
  Duplicate events only cause another reconciliation. Retry incomplete listener
  publications after five minutes. The scheduled order scan runs every 15 seconds.
- Only a zero-total NO_PAYMENT_REQUIRED attempt or an accepted capture with matching
  INR amount, currency and hold deadline can enter CONFIRMING. A failed attempt alone
  remains retryable. Payment terms mismatch routes to cancellation. No customer
  endpoint creates a paid attempt. An expired or released hold cannot be recreated.
- Re-read inventory by order ID, checking hold and store IDs. Only CONFIRMED stock
  permits CONFIRMED order and OrderConfirmed publication in one transaction.
  A lost confirm response is recoverable from the durable CONFIRMING intent, even
  past the original deadline. Cancellation releases the matching hold. A rejected
  charge needs a full reversal using a stable order-derived key. Payment owns
  duplicate and late charge reversals. Track outstanding and completed refunds
  independently from the order status. REFUNDED describes the tracked reversals,
  which may include an extra charge while the accepted payment remains valid.
- After confirmation retry cart completion until acknowledged. Match active cart
  owner, cart ID and revision, without re-evaluating inventory already reserved for
  this purchase. A changed, completed or missing cart is a safe no-op. Keep the
  existing quote-based completion operation available for its original callers.

## Verification

Exercise V54 upgrade and fresh V55, duplicate payment notifications, retry after a
lost confirmation response, competing decisions, terms mismatch, expired batches,
free orders, last-pack checkout and cart edits. Verify real restart and provider
flows before enabling paid checkout. No live fulfillment consumer is introduced.
