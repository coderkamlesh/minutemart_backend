# 0020 — Payment attempts and full refunds

Accepted 2026-12-16 for the provider-independent portion of Phase 5.3.

## Scope and authority

Payment is closed and has no business module dependencies. A trusted order caller
owns authorization, order ID, server total and the actual inventory deadline.
Call PaymentApi outside the order write transaction. No customer payment route,
provider credentials, provider network calls or inbound HTTP callbacks are enabled.
UPI prepaid with automatic capture is the intended first integration.

## Attempts

- startPayment(orderId, amount, currency, operationKey, expiresAt) accepts nonnegative
  INR with at most two fractional digits of value. Deadlines use database microsecond
  precision. The result contains paymentId, attemptId and status.
- One payment fixes the terms for an order. Under a payment row lock, the same key
  returns the original attempt with its current status, including after the deadline.
  Changed terms conflict. A new key requires a live deadline and all prior attempts
  FAILED. A zero total records NO_PAYMENT_REQUIRED and skips the provider.
- Commit PENDING before provider interaction. A timeout marks UNKNOWN. The future
  adapter must use the attempt ID as the stable operation identity and resolve
  uncertainty by authoritative lookup before another charge. Bind the provider and
  unique attempt reference only from trusted responses or lookup.
- findByOrderId supplies attempts, the accepted attempt ID if present, and refund
  outcomes. CAPTURED records money movement. Only an accepted capture is eligible
  for subsequent order confirmation, subject to the order and hold checks in 5.4.

## Verified outcomes and refunds

PaymentReconciliation accepts trusted internal outcomes only. A future adapter must
authenticate the raw callback before constructing VerifiedOutcome. Never invoke it
from browser return data. Check order, bound attempt reference, provider, full amount
and currency. Keep normalized delivery facts without raw payloads or secrets.

Deduplicate provider event IDs separately from capture and refund references.
A capture supersedes a reported failure. A delayed failure cannot undo a capture.
Accept at most one charge per order before the deadline at processing time. Late
or additional charges create separate pending full refunds. requestRefund(orderId,
operationKey) targets the accepted charge only. The same key returns the existing
refund; a second key conflicts. A refund completes only after a matching verified
outcome, including its actual provider refund reference.

Applied outcomes and domain events share a transaction. PaymentCaptured,
PaymentAttemptFailed and PaymentRefunded use the stored delivery UUID as event ID.
Spring Modulith records publications for registered transactional listeners.
No order listener exists yet; integrate idempotent consumers in 5.4 and use the
order-scoped lookup for reconciliation. A failed attempt alone is not terminal
order failure. Recheck payment and reservation state before releasing stock.

## Deferred integration

Choose a provider, verify its documentation, then implement dispatch, signature
checks, provider lookup, refund execution and recovery for pending work. Test forged
requests, timeout after provider acceptance and sandbox refunds before enabling
paid checkout. V54 does not move money or implement settlement.
