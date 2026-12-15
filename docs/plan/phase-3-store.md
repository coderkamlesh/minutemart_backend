# Phase 3.10–3.17 — Dark stores

[Roadmap](README.md) · [Store schema](../../src/main/java/com/minutemart/quickcommerce/store/internal/schema.txt)

**Implemented, verification pending.** See [transfers and placement](phase-3-transfers.md) and [inventory operations](phase-3-inventory-operations.md).

## 3.10 — Dark store management (V31)

ADMIN routes under `/api/v1/admin/stores`:

- POST creates a DRAFT (201). Supply the active warehouse ID in details. Code is normalized to uppercase, unique and immutable. Timezone is Asia/Kolkata. New stores do not accept orders.
- GET the collection with optional status, zero-based page and size 1–100 (default 20), or GET `/{id}`.
- PUT `/{id}?version=...` replaces details only. A store has one primary warehouse. Reassignment must preserve historical request snapshots.
- PATCH `/{id}/activate?version=...` or `/{id}/deactivate?version=...`. DRAFT → ACTIVE ⇄ INACTIVE. Deactivation disables order intake; activation never enables it.
- Create, update and activation require an active warehouse through warehouse::api. The eligibility check locks the warehouse for the current transaction. Deactivation remains possible after warehouse suspension. Recheck eligibility at future replenishment decisions.
- Creation and transitions append the actor, timestamp and resulting version to operational history in the same transaction. Duplicate code, stale version, invalid transition and unavailable warehouse return 409.

Example POST (replace the warehouse ID):

```json
{
  "code": "DS-AHM-001",
  "details": {
    "replenishmentWarehouseId": "11111111-1111-4111-8111-111111111111",
    "name": "Satellite Dark Store",
    "address": "Satellite Road",
    "city": "Ahmedabad",
    "state": "Gujarat",
    "postalCode": "380015",
    "latitude": 23.03,
    "longitude": 72.52,
    "storageCapacityM3": 150
  }
}
```

Verify V31, module boundaries, ADMIN isolation, inactive/missing warehouses, concurrent duplicate creation, stale edits, transition history rollback and order intake on reactivation.

## 3.11 — Zones and bins (V32, implemented, verification pending)

- ADMIN zones: `/api/v1/admin/stores/{storeId}/zones`. POST `{"code":"COLD","details":{"name":"Cold room","storageType":"CHILLED"}}`.
- ADMIN bins: append `/{zoneId}/bins`. POST `{"binCode":"C-01","details":{"capacityM3":12.5}}`. Occupied volume starts at zero and is read-only.
- Both collections: GET with optional status, page (zero-based) and size (1–100); GET `/{id}`; PUT `/{id}` with details alone; PATCH `/{id}/activate` or `/{id}/deactivate`. PUT and PATCH require the current child version as a query parameter.
- DRAFT → ACTIVE ⇄ INACTIVE. Codes normalize to uppercase. Parent status changes preserve child statuses. Occupied zones cannot change storage type. Bin capacity cannot drop below occupancy.
- Verify V32, ADMIN access, parent scoping, duplicate codes, stale versions, inactive ancestors, occupied storage, exact capacity and concurrent bin edits versus store downsizing.

ADMIN manages zones and bins. Codes are immutable and unique within the parent. Use catalog storage types. Require active ancestors for activation and use. Lock the store before layout changes and downsizing. Count all bins against capacity, including inactive bins. Enforce 0 ≤ occupied ≤ capacity in m³. Relocate stock before disabling occupied storage. Verify concurrent capacity allocation and parent isolation.

## 3.12 — Staff (V33, implemented, verification pending)

ADMIN base: `/api/v1/admin/stores/{storeId}/staff`.

- POST `{"accountId":"<uuid>","designation":"PICKER"}` creates an active assignment (201). Reactivate an existing inactive assignment instead of creating a duplicate.
- GET the collection with optional status, designation, page (zero-based) and size (1–100). GET `/{id}` uses the assignment ID, scoped to the store.
- PATCH `/{id}/designation` with `{"designation":"MANAGER"}`, or PATCH `/{id}/activate` or `/{id}/deactivate`. Supply the current assignment version as a query parameter. Deactivation remains possible after account or store suspension. A designation change does not reactivate an assignment.
- Each assignment version appends history and publishes StoreStaffChangedEvent in one transaction. The listener locks the account and recomputes both roles across current active assignments. Refresh the token after synchronization. Incomplete events at least five minutes old are retried every five minutes.
- Verify V33, ADMIN isolation, foreign assignment IDs, stale versions, concurrent assignment, role retention across stores, final revocation, rollback, blocked accounts and event replay.

ADMIN assigns an active account once per active store. Keep assignment versions and history. MANAGER maps to STORE_MANAGER; RECEIVER, STORE_KEEPER, PICKER, PACKER and DISPATCHER map to STORE_STAFF. Follow [ADR 0005](../adr/0005-warehouse-staff-roles.md) for identity reconciliation, retries and last-assignment revocation. Check live account, assignment, store and claim on each operation. Verify multi-store grants and delayed events.

## 3.13 — Hours and controls (V34, implemented, verification pending)

All writes take the latest `?version=...` from `storeVersion` (the dark store version). Store edits, calendar edits and manual controls share this version. Reload on conflict. All dates and times use Asia/Kolkata.

### ADMIN schedule

Base: `/api/v1/admin/stores/{storeId}/operating-hours`. GET returns the week and exceptions from yesterday onward. PUT replaces all seven distinct weekdays atomically. An unconfigured week is closed.

```json
{"days":[
  {"dayOfWeek":"MONDAY","window":{"mode":"OPEN","opensAt":"07:00","closesAt":"23:00"}},
  {"dayOfWeek":"TUESDAY","window":{"mode":"ALL_DAY"}},
  {"dayOfWeek":"WEDNESDAY","window":{"mode":"CLOSED"}},
  {"dayOfWeek":"THURSDAY","window":{"mode":"OPEN","opensAt":"07:00","closesAt":"23:00"}},
  {"dayOfWeek":"FRIDAY","window":{"mode":"OVERNIGHT","opensAt":"22:00","closesAt":"06:00"}},
  {"dayOfWeek":"SATURDAY","window":{"mode":"OPEN","opensAt":"08:00","closesAt":"23:00"}},
  {"dayOfWeek":"SUNDAY","window":{"mode":"CLOSED"}}
]}
```

- CLOSED and ALL_DAY take no times. OPEN requires opening before closing; OVERNIGHT requires opening after closing. Use local times to whole seconds. Opening is inclusive and closing exclusive. Adjacent windows may touch but cannot overlap, including Sunday into Monday.
- PUT `/exceptions/2027-01-26` with `{"window":{"mode":"CLOSED"},"reason":"Holiday"}` or another mode. DELETE the same path to restore regular hours. Configure the week first. Only current and future dates can change.
- A regular CLOSED weekday starts no window but allows yesterday's overnight hours to finish. A date exception overrides the entire date from midnight, including any incoming overnight hours. An overnight exception can carry into a regular next day. Removing an exception rechecks overlaps.

### Order intake

ADMIN or active assigned MANAGER: GET `/api/v1/stores/{storeId}/order-intake`. PATCH the same path with `/pause` or `/resume` and `{"reason":"Maintenance"}` (nonblank, up to 500 characters). Each change records the actor, action, reason, time and resulting version. Requires an active store. Resume requires a configured week, and may be set outside opening hours.

`acceptingOrders` is the manual switch. `openNow` evaluates the calendar. `eligible` requires both and ACTIVE status. Deactivation resets the switch. `store::api` exposes `StoreOperationsApi.canAcceptOrders(storeId)` for current eligibility. Delivery coverage, capacity and stock remain separate checks.

Pending: V34, module boundaries, calendar tests, authorization and assignment isolation, stale concurrent writes, rollback with history, exception deletion, and pause/deactivate/reactivate behavior.

## 3.14 — Assortment (V35, implemented, verification pending)

ADMIN or an active assigned MANAGER with STORE_MANAGER: `/api/v1/stores/{storeId}/assortment`.

- POST `{"skuId":"<uuid>","levels":{"reorderLevel":30,"maximumStockLevel":150}}` creates a listed item (201). One row per store and catalog SKU, including unlisted entries. Adding or relisting requires an active store, active SKU and an active bin in an active zone matching the current SKU storage type.
- GET the collection with optional `listed`, zero-based `page` and `size` (1–100). GET `/{skuId}` by catalog SKU ID, not the assignment ID.
- PUT `/{skuId}/levels?version=...` with `{"reorderLevel":20,"maximumStockLevel":100}`. Levels are nonnegative whole catalog packs. Listed items require reorder below maximum. Unlisted items may use zero for both.
- PATCH `/{skuId}/unlist?version=...` or `/{skuId}/list?version=...`. Use the assortment row version for every update. Unlisting preserves the row, thresholds and physical stock. It remains possible after catalog or storage deactivation.
- The stored listing flag is a management decision. `StoreAssortmentApi.eligibleSkuIds` filters candidate IDs by listing, active catalog status and the current storage hierarchy in bulk. Recheck at demand creation and submission. Bin free space, availability, prices and opening hours are separate checks.

Pending: V35, module boundaries, level tests, manager isolation, stale writes, concurrent duplicate creation, changing storage compatibility, inactive SKU filtering and stock preservation.

## 3.15 — Manual requests (V36, implemented, verification pending)

Base: `/api/v1/stores/{storeId}/replenishment-requests`. All routes require STORE_MANAGER and a current MANAGER assignment for the active store and active account. ADMIN alone is insufficient.

POST a draft with 1–500 distinct SKUs and positive whole pack counts. Priority: NORMAL, HIGH or URGENT.

```json
{
  "idempotencyKey": "demand-001",
  "draft": {
    "priority": "HIGH",
    "lines": [{"skuId":"11111111-1111-4111-8111-111111111111","requestedQuantity":120}]
  }
}
```

- POST returns 201. Retry the original priority and ordered lines with the same store and key to retrieve the current saved result (200), even after edits. Changed payload returns 409. A new demand needs a new key. The server derives the actor, request number, source warehouse and SKU snapshots.
- GET the collection with optional status, page (zero-based), size (1–100). GET `/{id}` returns request and lines; GET `/{id}/history` returns status changes newest first. Creation and transitions record actor, time and resulting request version. Draft edits advance the version without adding a status change.
- PUT `/{id}?version=...` takes the draft object alone and replaces all draft lines and priority. Draft line IDs may change. Use `request.version` from details for writes.
- PATCH `/{id}/submit?version=...` freezes the order and quantities. Creation, replacement and submission require the original active warehouse, listed active SKUs and compatible active storage. A changed storage type requires a draft edit. Warehouse reassignment requires cancellation and a new draft. Submitted requests retain their original source.
- PATCH `/{id}/cancel?version=...` with `{"reason":"Demand withdrawn"}` (1–500 nonblank characters) cancels DRAFT or SUBMITTED requests even if the source or SKU is no longer eligible. Cancellation is terminal. Approval quantities remain null pending review. No inventory movements or reservations occur.
- The store lock serializes writes. Lock order for demand decisions: store, source warehouse, identity account. Review must serialize against the same store before changing the request.

Pending: V36, module boundaries, lifecycle and replay tests, manager isolation, concurrent creation, stale edits, replacement rollback, deactivated storage, warehouse reassignment and competing submit/cancel operations.

## 3.16 — Review (implemented using V36, verification pending)

Base: `/api/v1/warehouses/{warehouseId}/replenishment-requests`. Requires WAREHOUSE_MANAGER and a current MANAGER assignment at the active source warehouse, with an active account. ADMIN alone cannot review. Store owns the request; warehouse::api checks access using the authenticated actor.

- GET `/pending` returns SUBMITTED requests, URGENT before HIGH before NORMAL, then earliest submission. Supports zero-based page and size 1–100.
- GET `/{id}` returns the submitted snapshot, line IDs and any final decisions. Requests never submitted are hidden. Reassigning a store does not move a submitted request to another warehouse.
- PATCH `/{id}/review?version=...` with the latest request version. Send exactly one decision per saved line, in any order. Use the request item ID, not the SKU ID. Each quantity is a whole pack count from zero through the requested quantity. Each shortfall, including zero, needs a nonblank decisionReason. The overall reviewReason is optional. Both reason fields allow up to 500 characters.

```json
{
  "reviewReason": "Limited supply",
  "lines": [
    {"requestItemId":"11111111-1111-4111-8111-111111111111","approvedQuantity":80,"decisionReason":"Only 80 packs available"},
    {"requestItemId":"22222222-2222-4222-8222-222222222222","approvedQuantity":0,"decisionReason":"Out of stock"}
  ]
}
```

Full quantities on all lines yield APPROVED, all zero yields REJECTED, otherwise PARTIALLY_APPROVED. Line decisions, reviewer, time, status and history commit together. Review and cancellation use the same store lock. A stale or repeated review returns 409; reload details after a lost response. Approval does not reserve or move inventory.

Pending: review unit tests, module verification, warehouse isolation, inactive assignments, priority ordering, invalid line rollback, concurrent reviews, cancellation races and history consistency.

## 3.17 — Inventory handover (Store producer implemented, verification pending)

Review publishes one immutable `store::events` → `ReplenishmentRequestApprovedEvent` in the review transaction for APPROVED and PARTIALLY_APPROVED requests. The payload includes the original source and destination, request ID and version, priority, reviewer, time and positive approved lines with stable item IDs and pack quantities. A rejected or cancelled request produces no authorization. Review endpoints are unchanged.

V36 is the durable source. Inventory consumes approvals from Phase 3.20 onward. A bounded startup scan replays saved approvals in separate transactions. See [ADR 0007](../adr/0007-store-inventory-replenishment.md) for recovery and deduplication. Publication alone does not confirm transfer creation.

Pending: event tests, module boundaries, review rollback, transaction registration with a real listener, backfill versus live overlap and duplicate delivery with one resulting transfer.

Inventory creates transfer allocations, tracks dispatch and transit, and records store receipts. Store owns physical capacity. Inventory owns placement and automatic suggestions; Store owns requests.
