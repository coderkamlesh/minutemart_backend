# MinuteMart — Phases 4–6 implementation handoff

**Resume: verify V51, the 4.1/4.3 audit changes and the 4.4 search slice. Then start 5.1 cart decisions.** The recorded test pass through V50 predates these edits. Remaining policies and contracts require approval.

## Fresh-session prompt

> Work from minutemart_backend. Read AGENTS.md, docs/plan/README.md and docs/plan/phase-4-6-handoff.md. Compare the latest handoff entry with source, migrations and ADRs. If Phase 3 verification is pending, identify missing evidence first. Otherwise take the first unblocked slice. Propose only its decisions, affected paths, contract/schema delta, recovery and checks. Wait for required approvals. Implement one approved slice, record evidence and the next exact action, then stop. Do not install dependencies or execute builds/tests without an explicitly requested command.

## Working rules

1. Follow the [roadmap](README.md) and [project rules](../../AGENTS.md). Close the [Phase 3 checklist](phase-3-inventory-operations.md#verification-pending) before 4.1. Record any explicit deferral and owner. Demonstrate each phase exit before starting the next.
2. Read `pom.xml`, current package declarations, relevant owner APIs, nearest controller/service/test and latest migrations. Paths below are relative to `src/main/java/com/minutemart/quickcommerce/` unless stated. Reuse changes since V47. Source presence means implemented, not verified.
3. Confirm decisions for the current slice only. Present request/result examples, permissions, errors, constraints and affected paths before schema, public API, architecture or unspecified multi-file changes. Record significant decisions in ADRs. Check version-sensitive APIs against pinned versions.
4. Use module-owned schema-qualified tables, named constraints, IDs across owners and globally next free versions in `src/main/resources/db/migration/`. Decide how to quote the `order` schema before DDL. Preserve deployed migrations. No speculative tables, dependencies or infrastructure.
5. For each write define actor, idempotency scope, canonical payload, conflict behavior and transaction boundary. Persist intent before side effects. Retry uncertain operations with the same ID. Keep remote calls outside transactions. Use the existing publication registry for completed facts. Define deduplication, retry and reconciliation owners. Exclude personal data from logs and broad events.
6. Include business, unauthorized, stale, replay and race cases as applicable. Record actual checks separately from pending checks, including module verification, schema validation and fresh/upgrade migration paths. Update the log and roadmap resume marker when approved, otherwise return the entry in chat.

## Historical integration points at V47 (see handoff log for changes)

- `customer/api/CustomerAddressApi.java`: `findAddress(customerId, addressId)` returns an optional snapshot. Follow `customer/internal/web/CustomerAddressController.java` and its service for authenticated account → customer mapping. Never trust a body customer ID or assume account ID equals customer ID.
- `catalog/api/CatalogSkuApi.java`: `findSkusByIds` hydrates known IDs; it does not enumerate candidates. Existing SKU creation/status events do not establish complete product edit coverage. Verify parent publication too.
- `store/api/StoreOperationsApi.canAcceptOrders` checks intake, not coverage. `StoreAssortmentApi.eligibleSkuIds` checks candidate eligibility, not price, stock or hours. `inventory/api/InventoryAvailabilityApi.store` returns unexpired free packs, not a reservation.
- [ADR 0012](../adr/0012-order-reservations.md), `inventory/api/StockReservationApi.java` and `V46__customer_stock_reservations.sql`: one order, one store, all-or-nothing hold, 1–500 distinct positive SKU lines. Unique order and store/key; key length ≤100. ACTIVE expires at 15 minutes or earlier batch expiry. CONFIRMED survives timeout. Neither deducts on-hand. RELEASED and EXPIRED cannot be revived. Consumption is missing.
- [ADR 0013](../adr/0013-inventory-reconciliation.md): extend comparisons when posting new movements. Never rewrite balances to hide discrepancies.
- `pricing`, `promotion`, `serviceability`, `search` and `notification` lack root package declarations at baseline. Inspect existing scaffolding elsewhere. Keep modules closed; declare only used named interfaces and exact dependencies, including explicit empty lists where appropriate.

### Proposed dependency directions — consumer → owner

| Consumer | Contracts used across slices |
|---|---|
| pricing / promotion | Catalog and store validation as needed; promotion receives base amounts |
| serviceability | customer and store APIs |
| search / cart | serviceability, catalog, store, inventory, pricing and promotion APIs |
| order | cart, customer, serviceability, inventory and payment APIs; payment events |
| payment | No order imports; order ID is a value |
| fulfillment | order events and API, inventory and store APIs |
| delivery | fulfillment events and API; order API for approved outcome reporting |
| notification | owner events and approved recipient/preference APIs |

Review before implementation. Order consumes payment facts, so payment must not listen to order events. Fulfillment consumes order facts, so order must not subscribe back to fulfillment or delivery. Proposed solution: downstream workers report outcomes to narrow upstream commands with durable retry. Each owner commits local state independently.

## Phase 4 — Product discovery

### 4.1 Pricing

- **Decide:** currency, precision, authority, tax inclusion, fallback and scheduled replacement. Proposed MVP: admin-managed store/SKU price per pack, INR, two decimals, tax inclusive, no fallback. Procurement cost is separate.
- **Build:** pricing-owned `[start, end)` intervals with optional open end, positive amount and revision. Validate owner references. Prevent overlapping writes under concurrency. Preserve history. Admin schedule/list/end; batch lookup `(storeId, skuIds, asOf) → amount, currency, priceId, validity` per match. Missing price means unavailable.
- **Accept:** adjacent intervals switch at the boundary; simultaneous overlaps cannot both win; wrong store, missing price, unauthorized edits and supplier cost changes cannot alter the quote.

### 4.2 Promotion | after 4.1

- **Decide:** eligibility, stacking, caps, rounding and zero-payable policy. Proposed MVP: automatic store/SKU fixed or percentage reduction, highest saving per line, stable promotion ID breaks ties. Defer codes and quotas.
- **Build:** admin lifecycle and side-effect-free batch evaluation at the pricing instant. Return rule/version, reason, base, discount and net. Round once per line using approved mode. Reject invalid rules and currency mismatches; prevent negative totals.
- **Accept:** deterministic ties, expiry and disabled offers; previews consume nothing. Example: 2 × INR 50 with 10% off versus INR 4 off per pack → INR 90, not INR 82.

### 4.3 Serviceability | independent of prices

- **Decide:** coverage model, overlap ranking, closure fallback and capacity. Proposed MVP: normalized country/postal code → ranked store mappings, priority then store ID, first accepting store.
- **Build:** admin-managed coverage; resolve owned address against active mappings and live intake. Return store, decision time and coverage revision or distinguish uncovered from temporarily closed. Re-resolve on edits and checkout. Never silently reroute a populated cart.
- **Accept:** foreign/deleted address, malformed location, uncovered area, overlapping ranks, closure and reopening. Submitted store ID cannot override resolution.

### 4.4 Search | after 4.1–4.3

- **Decide:** fields, ordering, page limits and unavailable-item visibility. Proposed MVP: live composition. Add a bounded catalog-owned query for published candidates with stable cursor and tie-breaker.
- **Build:** resolve address → fetch candidates → batch-check assortment, free packs and prices → evaluate one-pack offers. Return display, pack, store, amounts and quote time. Bound over-fetch; advance cursor by last examined candidate. Recheck at cart and checkout.
- **Phase 4 exit:** close the preferred of two overlapping stores and verify the next store's prices. Remove publication, price or stock and verify exclusion. Uncovered addresses get no purchasable results. Verify sparse pages neither loop nor skip eligible items.

## Phase 5 — Commerce

### 5.1 Cart and authoritative quote | after Phase 4 exit

- **Decide:** cart uniqueness, limits, expiry, store switch, fees and quote lifetime. Proposed MVP: one active customer cart, one store, one line per SKU, explicit replace on store change, no hold. Stay within reservation limits.
- **Build:** owner-scoped read/add/set/remove/clear with expected revision. Batch-revalidate eligibility, availability and pricing. Show invalid lines with reasons but block checkout. Return server totals and fingerprint covering revision, address content/version, store, quantities, price/offer revisions, fees and currency. Expose fresh checkout evaluation and conditional completion via `cart::api`.
- **Accept:** stale edits conflict; address, price or quantity drift invalidates acceptance. Completing an older revision cannot clear later edits. Cart writes never reserve stock.

### 5.2 Order intent and reservation | after 5.1

- **Decide:** retry scope, quote acceptance, cancellation cutoff and snapshot retention. Approve orchestration. Keep paid checkout unavailable until 5.4.
- **Build:** authenticate; look up `(customer, checkoutKey)` before checking mutable cart state. Same canonical request returns existing order; changed payload conflicts. Prevent different keys buying the same revision twice. Re-evaluate quote and owned address; ensure saved snapshot matches accepted quote.
- Persist order ID, immutable delivery/item snapshots, totals, cart revision and RESERVING intent. Call `reserve` with stable order-derived key and canonical pack lines. Save reservation ID and actual deadline before AWAITING_PAYMENT. On uncertain response use `getByOrderId` and retry the same command. Define how terminal failure permits a fresh cart revision.
- **Accept:** competing last-unit orders produce one hold; duplicates produce one order. Crash after reserve recovers without a second hold. No payment on shortage or expiry.

### 5.3 Attempts and refunds | after 5.2 contract

- **Decide:** provider, method, capture timing, retry window, refunds and zero-total handling. Proposed MVP: one prepaid method, full refunds only. Verify provider docs and dependencies before integration.
- **Build:** payment owns attempts, provider references, callback identities and refunds. Order initiates with order ID, amount, currency and operation key. Persist intent before provider interaction. Verify callback authenticity, reference, amount and currency. Deduplicate provider events and business outcomes independently. Browser return is not proof.
- Publish durable success, failure and refund facts. Resolve unknown outcomes through provider lookup before retry. Refund extra captures. Expose scoped reconciliation lookup.
- **Accept:** forged or mismatched callback, duplicate success with different delivery ID, failure after success, timeout after provider acceptance, duplicate refund and delayed result.

### 5.4 Confirmation, cancellation and recovery | after 5.2–5.3

| Observed facts | Order-owned action |
|---|---|
| Valid capture, payable order | Persist confirmation intent; call `confirm` with order and hold IDs. Only CONFIRMED permits order confirmation and `OrderConfirmed` publication. Complete purchased cart revision idempotently. |
| Capture after expiry, release or cancellation | Never recreate stock or dispatch. Track refund pending until reversal is confirmed. |
| Terminal payment failure, abandonment or permitted cancellation | Serialize against confirmation, stop new attempts, release matching hold with reason, reconcile uncertain capture and refund if paid. |
| Timeout or restart | Load payment and reservation facts, replay missing step with original key. Escalate unresolved mismatches with owner and age. |

Serialize by order revision and recheck after external steps. Recover a confirmed hold stranded before order commit. Track refunds separately from stock. Provide customer-owned status/history and scoped operational investigation.

**Phase 5 exit:** demonstrate success, last-unit race, abandonment, cancel versus capture, midnight expiry, late success, duplicate callback and restart. Reconcile order, charge, refund, hold and cart revision. No orphan confirmed hold or fulfillment fact for a rejected order.

## Phase 6 — Order execution

### 6.1 Pick authorization and tasks | after Phase 5 exit

- **Decide:** cancellation cutoff, staff assignment, pick deadline, shortage policy and physical posting point. Proposed MVP: order grants an atomic pick claim against cancellation; no substitutions or partial delivery. Approve posting and bin-capacity ADR before physical actions.
- **Build:** consume `OrderConfirmed` once per order, create recoverable task, claim via order API and verify assigned store staff. Inventory exposes scoped confirmed allocations: SKU, batch, bin, quantity and expiry. Recheck before handling. Record scans with operation IDs.
- **Accept:** delayed event after cancellation, competing pickers, wrong store/bin/lot, expired confirmed lot and crash after claim. Freeze shortages; reconcile staged packs and quarantine/count discrepancies before release and refund.

### 6.2 Consume, pack and handoff | after 6.1

- **Build:** inventory owns idempotent consumption by order/hold and allocation. At physical removal lock and recheck allocations, decrease on-hand and reserved equally, post one movement per allocation and prevent later release. Extend reservation states, database checks, ledger and reconciliation together. Account for store bin capacity once using approved ownership and compensation rules.
- Fulfillment records pack identity, scan totals and custody. Publish `PackageReady` only after complete posting and packing. Failed pickup retains store custody. After posting, use inspected returns rather than releasing consumed stock.
- **Accept:** 5 on-hand and 2 reserved → consume 2 → 3 on-hand and 0 reserved. Replay changes nothing. Exercise multi-bin rollback, capacity update failure, crash after posting and repeated scans.

### 6.3 Delivery and failed handoff | after 6.2

- **Decide:** eligibility, assignment, pickup/delivery proof, retry limits, return destination and refund trigger. Proposed MVP: manual assignment, one active partner per package.
- **Build:** deduplicate `PackageReady`, assign eligible partner and authorize only that partner for pickup. Fulfillment validates assignment proof and records one custody transfer via its API. Recover lost responses by transfer ID. Progress through picked up → in transit → delivered, or failed attempt → retry / return pending → returned. Report outcomes to order idempotently. Restrict address access to active assignments.
- **Accept:** competing assignments, reassignment invalidating old authority, failed pickup, lost acknowledgement, duplicate proof, out-of-order completion and inspected return. No automatic restock on failure.

### 6.4 Notifications and end-to-end recovery | after 6.3

- **Decide:** channel/provider, mandatory versus optional messages, consent, retry budget and retention. Start with confirmed, dispatched, delivered, cancelled and refund-completed milestones. Choose one producer per milestone.
- **Build:** consume facts, resolve recipients/preferences through approved APIs, suppress obsolete milestones and persist outcomes by milestone instance, recipient and channel. Bound retries with backoff. Use provider idempotency where available; investigate ambiguous sends before replay. Notification failures must not block commerce.
- **Phase 6 exit:** trace one order from address to delivery and another through failed pickup, retry and return. Replay events across restart. Show one task, one posting per allocation, one custody transfer, consistent timeline, reconciled refund and no duplicate messages in the replay scenario.

## Handoff log

| Slice | Status | Evidence / decision | Resume |
|---|---|---|---|
| 3.27 | Implemented; tests passing | V46–V47, ADRs 0012–0013; full `mvn test` passed on 2026-12-15; see roadmap for per-slice checks | Done |
| 4.1 | Implemented; tests passing | V48, ADR 0014, `pricing` module, `PricingApi`, `StoreOperationsApi.exists`, admin routes in `SecurityConfig`; `mvn test` passed on 2026-12-15 | Done |
| 4.2 | Implemented; tests passing | V49, ADR 0015, `promotion` module, `PromotionApi.evaluate`, admin routes `/api/v1/admin/promotions` in `SecurityConfig`, automatic FLAT/PERCENTAGE per-line offers with highest saving per line and lowest UUID tie-break; `mvn test` passed on 2026-12-15 | Done |
| 4.3 | Implemented; tests passing | V50, ADR 0016, `serviceability` module, `ServiceabilityApi.resolve`, India-only postal coverage with priority fallback and coverage revision, admin routes `/api/v1/admin/serviceability/coverage` in `SecurityConfig`; `mvn test` passed on 2026-12-15 | Superseded by audit below |
| 4.1 / 4.3 audit | Implemented; verification pending | V51, ADRs 0014 and 0016. Repeated shortening, null requests, consistent coverage projection, no-op priority protection and StoreOperationsApi.acceptingStoreIds. Regression tests added, not executed. | Verify fresh and V50 upgrade paths, module boundaries, pricing and coverage suites, concurrent revision pairing and batch query count before 4.4. |
| 4.4 | Implemented; verification pending | ADR 0017. Live composition over existing owner APIs: catalog candidate cursor query, `CustomerIdentityApi`, `GET /api/v1/customer/search`, no migration. Tests added, not executed. | Verify candidate pagination, search suites and module boundaries before 5.1. |
| 5.1–6.4 | Planned | Proposals only | 5.1 cart |

Append per session: `slice | status | approved decisions/ADR, changed paths, migration, contract, checks actually run and result | pending risks, next exact action`. Use sanitized traces for phase exits. Never record credentials or real customer data.
