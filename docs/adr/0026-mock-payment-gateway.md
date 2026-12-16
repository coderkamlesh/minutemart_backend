# 0026 — Payment gateway contract and mock checkout

Accepted 2026-12-16. Extends ADR 0020 for development and test simulation.
There is no live payment, external SDK, public webhook endpoint or new schema.

## Activation and authority

The adapter, customer payment routes and simulation services require an active
dev or test profile and neither prod nor production. Use isolated databases.
Customer authentication, active customer resolution and order ownership apply
to every endpoint. Simulated captures can cause real reservation confirmation,
cart completion, refunds and pick tasks in that environment. Never connect these
profiles to production data. The order module provides the saved amount, INR
currency and actual hold deadline. The client cannot submit payment terms.

## Gateway boundary

PaymentGateway in payment/internal/gateway defines provider(), createPayment,
getPaymentStatus, verifyWebhook, createRefund and getRefundStatus. Use the
attempt UUID as the payment operation identity and the refund UUID as the
reversal identity. The provider-specific adapter owns external references.
Commit the attempt before dispatch. Mock references are deterministic.
Do not keep database transactions open during gateway interaction.

MockPaymentGateway holds simulated provider outcomes in memory. Payment attempts,
bindings, applied delivery facts and business refund outcomes remain in PostgreSQL.
The mock signature uses a random process-local HMAC-SHA256 key. MockCallbackHandler
verifies the simulated envelope before calling PaymentReconciliation. This is an
internal test protocol. A future real adapter must authenticate the original
provider callback bytes and headers, map provider facts, check references and
amounts, and implement durable lookup, retries and refund dispatch.

A restart discards the mock provider's memory and signing key. In particular an
UNKNOWN timeout may no longer resolve by LOOKUP. In an isolated development
environment use an explicit outcome simulation to complete the original attempt.
Never initiate a second charge to resolve uncertainty.

## Customer endpoints

All routes use the existing customer bearer token and ApiResponse envelope.
Base path: /api/v1/customer/orders/{orderId}/payments

- POST with {"operationKey":"checkout-1"} starts a positive, unexpired
  AWAITING_PAYMENT order. Read data.attempt.attemptId, data.provider and
  data.providerReference. Reuse the key for a retry while the order is payable.
  A different key requires a failed attempt and a live deadline.
- GET returns paymentId, terms, attempts, acceptedAttemptId and refunds.
  A foreign order or absent payment returns 404. Invalid payment state returns
  409. A zero total follows the existing NO_PAYMENT_REQUIRED path.
- POST /{attemptId}/simulate with {"scenario":"SUCCESS"} returns scenario,
  the applied attempt and an optional refundStatus. Simulation accepts only a
  MOCK attempt belonging to this order. Use the order status endpoint to
  observe asynchronous inventory confirmation and cart completion.

| Scenario | Effect |
| --- | --- |
| PENDING | Leave the new attempt pending. |
| SUCCESS | Apply a signed capture. |
| FAILURE | Fail an unresolved attempt. A capture remains final. |
| TIMEOUT | Mock accepts the charge; the application records UNKNOWN. |
| LOOKUP | Read the provider outcome and reconcile the same attempt. |
| DUPLICATE_CALLBACK | Repeat the existing capture or failure with the same event ID. |
| LATE_SUCCESS | Simulate a delayed capture after failure or expiry. Extra/expired captures require reversal. |
| REFUND_FAILURE | Simulate failure for an existing refund. It remains pending in payment. |
| REFUND_SUCCESS | Complete that full refund exactly once. |

Both refund scenarios require refundId from GET, for example
{"scenario":"REFUND_SUCCESS","refundId":"<existing-refund-uuid>"}.
Only the existing order/refund policies create refunds. To test an extra
capture, fail attempt A, start B with a fresh key, succeed B, then send
LATE_SUCCESS for A and inspect its refund. Use a fresh order for a timeout
test: TIMEOUT → LOOKUP → DUPLICATE_CALLBACK.
