# RFC-005: Idempotent Order Checkout, Payments & Crash Recovery

**Date:** 2026-12-27 | **Status:** IMPLEMENTED (Mock Payment Gateway; COD Planned Separately)  
**Modules:** `order`, `payment` | **Related ADRs:** [0019](../adr/0019-order-intent-reservation.md)–[0021](../adr/0021-order-confirmation-recovery.md), [0026](../adr/0026-mock-payment-gateway.md)

## 1. Problem Statement
Checkout coordinates cart validation, inventory reservation, payment capture, and order confirmation across closed modules. Network retries, double clicks, concurrent last-unit purchases, late payment webhooks, or server restarts mid-checkout must never create duplicate orders, orphan stock holds, or unrefunded captures.

## 2. Non-Goals
- Live third-party payment gateway network integration (explicitly deferred for learning project; mock gateway behind `PaymentGateway` contract is active in dev/test only).
- Cash on Delivery (COD) checkout (tracked as a future RFC).
- Partial refunds, split payments, or post-confirmation order edits.

## 3. Data Model & Migrations
- **Flyway Migrations:** `V53`, `V55` (`"order"` schema: immutable order/address/line snapshots, cart revision, reservation reference, durable confirmation/cancellation intents, status history), `V54` (`payment` schema: payment attempts, provider references, reconciliation/dedup records, full refund requests).
- **Key Constraints & Indexes:** Unique `(customer_id, checkout_key)` for checkout idempotency, unique `(customer_id, cart_id, cart_revision)` preventing different keys from buying the same cart revision twice, and provider/delivery deduplication keys on payment outcomes.

## 4. API Contract
- **Order (`/api/v1/customer/orders`):** Place order (`checkoutKey`, `cartRevision`, `quoteFingerprint`), list order history, get order detail, cancel order (pre-cutoff).
- **Payment:** Internal `PaymentApi` (initiate attempt, read order-scoped state, request full refund) + dev/test owner-scoped mock simulation endpoints (`ADR 0026`). `payment` never imports `order`—order ID is treated as an opaque value.
- **Events:** `payment` publishes capture/refund facts; `order` consumes them and publishes `OrderConfirmed` only after stock hold confirmation succeeds.
- **Handled Error Codes:** `400` invalid request, `403` live checkout disabled or foreign order, `409` idempotency payload mismatch, stale quote/revision, out-of-stock, or cancellation past cutoff.

## 5. Concurrency & Failure Modes
- **Double Clicks & Retries:** Lookup `(customer_id, checkout_key)` before inspecting mutable cart state; identical replay returns existing order (`200`), altered payload returns `409`.
- **Crash After Reserve / Capture:** Intent is persisted before external steps (`RESERVING → AWAITING_PAYMENT → CONFIRMING → CONFIRMED`). Recovery loads actual reservation and payment facts and replays the missing step using the original idempotency key.
- **Late Capture / Race With Cancel:** Captures arriving after hold expiry or cancellation never recreate stock or dispatch—they automatically trigger a tracked full refund.
- **Duplicate Webhooks:** Payment reconciliation deduplicates by both delivery ID and business outcome.

## 6. Trade-offs & Rollout / Rollback
- **Trade-offs:** Chosen sagas with durable intents and eventual consistency over distributed 2PC transactions, keeping DB transactions module-local and never holding DB connections open during gateway calls.
- **Rollout & Rollback:** Live checkout stays feature-flagged off until a real `PaymentGateway` adapter is plugged in; migrations `V53–V55` are additive.
