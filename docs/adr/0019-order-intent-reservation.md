# 0019 — Checkout intent and inventory reservation

Accepted 2026-12-16 for Phase 5.2.

## Contract

Customer routes use the active customer resolved from the authenticated account.
POST /api/v1/customer/orders/checkout accepts checkoutKey (opaque, 1–100 nonblank characters),
cartId, expectedRevision and the lowercase SHA-256 fingerprint from the cart.
The key is scoped to the customer. Compare the parsed UUID, revision and fingerprint
before re-evaluating a cart. A different payload or another key for a submitted
cart revision returns 409. A missing, invalid or changed quote also returns 409.

GET /api/v1/customer/orders/{id} returns 404 outside the owner scope. Both routes
return orderId, status and nullable expiresAt in the existing response envelope.
POST returns 202 during RESERVING, otherwise 200. Clients must inspect status:
STOCK_UNAVAILABLE and EXPIRED are terminal. To try again, edit the cart to create
a new revision and submit a fresh quote with a new key.

## Consistency and recovery

- Quote acceptance occurs at live evaluation. Store the address, pack quantities,
  pricing, discounts, totals and revisions from that evaluation with the order.
  Keep these snapshots for the order lifetime and exclude them from status responses.
  Later cart edits are independent. No cross-module locks or foreign keys.
- Quote the PostgreSQL schema "order" in both V53 and the entity mappings.
  Commit RESERVING and all items before contacting inventory. A unique customer/key
  and cart/revision settle concurrent submissions. Re-read the winner after rollback.
- Claim work under an order row lock for 30 seconds. Outside the order transaction,
  look up inventory by order ID first, then reserve sorted SKU packs using order:<uuid>
  only if absent. Inventory owns deduplication and expiry. Persist the returned ID
  and actual deadline in a separate transaction before reporting AWAITING_PAYMENT.
- Scan up to 50 due intents and 50 expired orders every 15 seconds. After 15 minutes
  without a hold, stop initiating new holds. An uncertain lookup stays pending.
  Only the inventory business error STOCK_UNAVAILABLE is a definitive shortage.
  An elapsed deadline is reflected on reads even before the scan catches up.
- Payment, cart completion and customer cancellation are unavailable in this slice.
  Phase 5.4 must coordinate cancellation before payment confirmation, late captures,
  conditional cart completion and expiry. Abandoned holds rely on inventory expiry.
