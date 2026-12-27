# RFC-006: Dark-Store Fulfillment, Delivery, Returns & Notifications

**Date:** 2026-12-27 | **Status:** IMPLEMENTED (`V66–V67` Verification Pending; Live GPS Planned Separately)  
**Modules:** `fulfillment`, `delivery`, `notification` | **Related ADRs:** [0022](../adr/0022-pick-authorization.md)–[0025](../adr/0025-package-ready-store-custody.md), [0027](../adr/0027-delivery-intake.md)–[0034](../adr/0034-notification-outbox.md)

## 1. Problem Statement
Once an order is confirmed, dark-store staff must accurately pick, scan, consume reserved stock, pack, and hand off the package to an authorized delivery partner—maintaining unbroken physical custody through delivery, failed attempts, inspected returns, refunds, and customer milestone notifications.

## 2. Non-Goals
- Automated rider dispatch, multi-stop routing, or live rider GPS streaming (GPS tracked as a future RFC).
- Partial deliveries or picker item substitutions.
- Live SMS/Push/Email provider integration (MVP uses pluggable log-only sender in `notification`).

## 3. Data Model & Migrations
- **Flyway Migrations:** `V56–V59` (`fulfillment`: pick tasks with 15m deadline, scan verifications, shortages, stock consumption state, immutable shipment packages & custody), `V60–V66` (`delivery`: package intake, store-scoped partner eligibility, manual assignments, two-party pickup handoff, delivery trips/proof, failed attempt retries, store return receipt & inspection), `V67` (`notification`: transactional outbox with deduplication key, retry backoff, 90-day retention).
- **Key Constraints & Indexes:** One pick task per confirmed order, unique `(order_id, milestone, recipient, channel)` with `ON CONFLICT DO NOTHING` in `notification`, and single active custody holder per package.

## 4. API Contract
- **Fulfillment (Store Keeper):** Claim pick task, inspect confirmed bin/batch allocations, record pack scans (with operation IDs), post consumption (`SCANNED → POSTING → REMOVED`), pack & publish `PackageReady` (custody = `STORE`).
- **Delivery (Admin / Store Keeper / Partner):** Approve store-scoped delivery partner, manually assign/reassign package, execute two-party pickup (partner 5m proof + different store keeper confirmation), start `IN_TRANSIT`, submit customer delivery proof (`DELIVERED`), log failed attempt (1 retry, then return to origin store), and receive/inspect returns (`SALEABLE`, `DAMAGED`, `EXPIRED`, `MISSING`).
- **Notification:** No public HTTP API; consumes `OrderConfirmed`, `PackageReady`, and `PaymentRefunded` events, resolving recipients strictly via `order::api`.
- **Handled Error Codes:** `403` wrong store/unassigned picker/invalidated partner authority, `409` duplicate scan/pickup, stale assignment version, expired lot, or shortage freeze.

## 5. Concurrency & Failure Modes
- **Competing Pickers & Reassignments:** Only the first authorized store keeper claims a task; manual delivery reassignment immediately invalidates the previous partner's pickup authority.
- **Consumption & Custody Safety:** Physical removal locks allocations, reduces on-hand and reserved equally, and updates store bin capacity atomically (`ADR 0024`). Failed pickups keep `STORE` custody; returned packages require human inspection (`RETURN_IN` restock only for `SALEABLE`) before triggering full refund.
- **Event Replay & Notification Isolation:** Startup backfills reconcile missed `OrderConfirmed`/`PackageReady` events. Notification outbox retries up to 5 times with exponential backoff (1, 2, 4, 8 min) then `ABANDONED`, never blocking commerce.

## 6. Trade-offs & Rollout / Rollback
- **Trade-offs:** Chosen two-party pickup handoff and inspected returns over single-click status updates or automatic restocking to prevent inventory shrinkage and custody disputes.
- **Rollout & Rollback:** Additive migrations (`V56–V67`); pending verification of `V66` returns, `V67` notifications, `V64` combined rerun, and fresh/upgrade Flyway paths before production release.
