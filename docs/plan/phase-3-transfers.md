# Phases 3.20–3.24 — Warehouse to dark store

[Roadmap](README.md) · [Approval contract](../adr/0007-store-inventory-replenishment.md) · [Posting and recovery](../adr/0008-stock-transfer-posting.md)

**Implemented, tests pass (full `mvn test`, 2026-12-15).** Transfer migrations: V39–V43. All quantities are positive whole catalog packs except decision fields, which may be zero.

## 3.20 — Approval and FEFO allocation (V39)

Inventory creates one transfer per approved replenishment request. Store replays existing approvals in pages on startup. Identical authorizations never reset reservations or dispatches. A conflicting authorization fails. The transfer keeps the source and destination from the submitted snapshot. A positive line may span multiple lots and bins; empty, blocked, expired and reserved stock are excluded.

- Warehouse base: `/api/v1/warehouses/{warehouseId}/stock-transfers`. Active assigned MANAGER or DISPATCHER can read.
- Store base: `/api/v1/stores/{storeId}/stock-transfers`. Active assigned MANAGER or RECEIVER can read transfers after the first dispatch. Site-specific role claims are required; ADMIN alone is insufficient.
- Both: GET collection with optional status, zero-based page and size 1–100; GET `/{id}` for the current transfer, demand progress, allocations, shipments, receipts and discrepancies; GET `/{id}/history` for newest-first changes. All mutations take the latest `?version=...` from `transfer.version`.
- Warehouse MANAGER: PATCH `/{id}/allocate` retries shortages and replaces ineligible reservations. No body. Pending quantities stay visible. A no-op does not increment the version. The expiry job releases expired reservations and blocks those packs. Dispatch cannot use them while the job is pending.

## 3.21 — Dispatch (V40)

Warehouse DISPATCHER: POST `/{id}/dispatches` with 1–500 distinct RESERVED allocation IDs. Select a subset for a split shipment. Each selected allocation is dispatched in full.

```json
{"idempotencyKey":"truck-001","allocationIds":["<allocation-id>"]}
```

A new posting returns 201, its postingId and current details. Retry the same ordered payload and key for 200, including after a lost response. A changed payload with the same key returns 409. The key is scoped to the transfer. Stock and movement changes commit atomically. Bin capacity is released asynchronously and idempotently.

## 3.22 — In-transit quantities (V41)

GET `/in-transit` under either base for outstanding dispatch lines, oldest first, with page and size. Use dispatchId and dispatchItemId for receiving. Outstanding = dispatched − physically received − explicitly short. Per SKU: approved = pending + reserved + inTransit + accepted + damaged + shortage. A shipment can be in transit while another part of the same demand still needs allocation.

Status follows current work: PENDING, PARTIALLY_ALLOCATED, ALLOCATED, IN_TRANSIT, PARTIALLY_RECEIVED, DISCREPANCY, RECEIVED or CLOSED_WITH_LOSS. An unresolved discrepancy takes precedence. Use the outstanding line queue to find shipments regardless of the overall status.

## 3.23 — Store receipt and discrepancy handling (V42)

Store RECEIVER: POST `/{id}/dispatches/{dispatchId}/receipts`. Use 1–500 distinct shipment line IDs from that dispatch. Idempotency is scoped to the dispatch. Use a new key for each new delivery.

```json
{"idempotencyKey":"delivery-001","lines":[
  {"dispatchItemId":"<dispatch-item-id>","acceptedQuantity":90,"damagedQuantity":5,"shortageQuantity":0,"reason":"Crushed cartons"}
]}
```

For 100 dispatched, this leaves 5 in transit, records 5 damaged and stages 90 for store putaway. Report shortage only when explicitly confirmed. The three counts must be nonnegative, total at least one and not exceed outstanding packs. Damage and shortage require a reason. Expired packs cannot be accepted; record unusable packs as damaged with an explanation. Expiry is inclusive in Asia/Kolkata.

Store MANAGER: PATCH `/{id}/discrepancies/{discrepancyId}/resolve` with `{"resolution":"REOPEN_TRANSIT","reason":"Carton found in vehicle"}`. For shortage use LOST or REOPEN_TRANSIT; for damage use DISPOSED after physical disposal. A decision closes the whole case once. Reopened packs need a separate receipt. Accepted packs are not available for sale until 3.24.

## Verification

`mvn test` passed on 2026-12-15. Check V39–V42 and module boundaries. Exercise old approvals, duplicate live/backfill delivery, conflicting payloads, site and role isolation, concurrent last-pack reservations, expiry while reserved, stale versions, rollback of a multi-line posting, late capacity events, split dispatch, partial receipt, explicit shortages, late arrivals and damage disposal. Reconcile one outgoing movement per dispatch line and zero store receipts posted to stock before putaway. Check V43 split placement, rollback and duplicate movement protection.

## 3.24 — Store putaway (V43, tests passing)

STORE_KEEPER or MANAGER: GET /pending-putaway?page=0 (100 lines), /{transfer}/receipts/{receipt}/putaway, /{transfer}/receipts/{receipt}/items/{item}/compatible-bins and /{transfer}/putaways/{id} under the store transfer base. STORE_KEEPER: POST /{transfer}/receipts/{receipt}/putaways?version=... with `{"idempotencyKey":"put-1","lines":[{"receiptItemId":"<uuid>","binId":"<uuid>","quantity":3}]}`. Use distinct receipt item/bin pairs. Repeat the ordered payload and key for a replay. See [ADR 0009](../adr/0009-store-placement.md).
