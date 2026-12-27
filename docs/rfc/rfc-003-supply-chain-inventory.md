# RFC-003: Supply Chain, Dark-Store Operations & Inventory Ledger

**Date:** 2026-12-27 | **Status:** IMPLEMENTED  
**Modules:** `warehouse`, `store`, `inventory` | **Related ADRs:** [0005](../adr/0005-warehouse-staff-roles.md)–[0013](../adr/0013-inventory-reconciliation.md)

## 1. Problem Statement
Delivering groceries within 30 minutes requires accurate stock visibility across central warehouses and hyperlocal dark stores without double counting, selling expired batches, or overselling the last available pack during concurrent customer checkouts.

## 2. Non-Goals
- Algorithmic demand forecasting or automated PO creation.
- Geometric 3D bin-packing simulation (bin capacity is volumetric in m³).
- Cross-module SQL joins across `warehouse`, `store`, and `inventory` schemas.

## 3. Data Model & Migrations
- **Flyway Migrations:** `V20–V25, V27–V28, V30` (`warehouse` schema: warehouses, zones/bins, staff, POs, goods receipts, QC inspections, putaway, supplier returns), `V31–V36` (`store` schema: dark stores, zones/bins, staff, operating hours, assortment, replenishment requests), `V29, V37–V47` (`inventory` schema: stock balances, movements ledger, expiry indexes, stock transfers, counts/adjustments, replenishment suggestions, customer stock reservations, reconciliation).
- **Key Constraints & Indexes:** Unique warehouse/store/zone/bin codes, idempotency keys scoped by warehouse/store, expiry indexes (`V38`), non-negative on-hand/reserved `CHECK` constraints, and unique active reservation per `order_id` (`V46`).

## 4. API Contract
- **Warehouse Ops (`/api/v1/admin/warehouses` & `/api/v1/warehouses/{warehouseId}`):** Warehouses, zones/bins, staff, POs (`ISSUED ⇄ ON_HOLD`, cancel), goods receipts, QC inspections, volumetric putaway, supplier returns.
- **Store Ops (`/api/v1/admin/stores` & `/api/v1/stores/{storeId}`):** Dark stores, zones/bins, staff, operating hours, SKU assortment, replenishment requests.
- **Inventory & Transfers:** Stock transfers (dispatch → transit → store receipt → store putaway), stock counts/adjustments, reconciliation, and internal module APIs (`InventoryAvailabilityApi`, `StockReservationApi`).
- **Handled Error Codes:** `400` expired batch acceptance or invalid qty, `403` unassigned staff/wrong designation, `409` stale version, idempotency payload mismatch, bin capacity overflow, or insufficient stock.

## 5. Concurrency & Failure Modes
- **Warehouse & Stock Locking:** Warehouse locks serialize PO issuance and goods receipts; stock reservation (`V46`) executes all-or-nothing under row locks so competing last-unit checkouts produce at most one hold.
- **Idempotent Retries:** POs, GRNs, transfers, and stock reservations accept caller idempotency keys; exact replay returns `200 OK`, changed payload returns `409 Conflict`.
- **Reservation Expiry:** `ACTIVE` holds expire after 15 minutes (or earlier batch expiry) without deducting on-hand; `CONFIRMED` holds survive timeout until physical pick consumption.
- **Reconciliation:** `ADR 0013` compares ledger movements against balances and flags discrepancies rather than silently overwriting balances.

## 6. Trade-offs & Rollout / Rollback
- **Trade-offs:** Chosen append-only movement ledger + materialized stock balances over computing stock on every read, trading extra write bookkeeping for fast availability queries and full auditability.
- **Rollout & Rollback:** Additive migrations (`V20–V47`); staff role sync (`WAREHOUSE_MANAGER`, `WAREHOUSE_STAFF`, store roles) runs asynchronously via Spring Modulith events with retry.
