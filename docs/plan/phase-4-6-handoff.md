# MinuteMart — Phases 4–6 implementation handoff

**Resume: verify V66 store returns and V67 notifications.** Returned packages are received by a store keeper and inspected. Notifications are queued to a log-only sender. Live checkout remains disabled. Mock customer payments are available in dev/test only.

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

### 5.1 Cart and authoritative quote | implemented in V52

- **Decide:** cart uniqueness, limits, expiry, store switch, fees and quote lifetime. Proposed MVP: one active customer cart, one store, one line per SKU, explicit replace on store change, no hold. Stay within reservation limits.
- **Build:** owner-scoped read/add/set/remove/clear with expected revision. Batch-revalidate eligibility, availability and pricing. Show invalid lines with reasons but block checkout. Return server totals and fingerprint covering revision, address content/version, store, quantities, price/offer revisions, fees and currency. Expose fresh checkout evaluation and conditional completion via `cart::api`.
- **Accept:** stale edits conflict; address, price or quantity drift invalidates acceptance. Completing an older revision cannot clear later edits. Cart writes never reserve stock.

### 5.2 Order intent and reservation | implemented in V53

- **Approved:** [ADR 0019](../adr/0019-order-intent-reservation.md). Keep paid checkout unavailable until 5.4.
- **Build:** authenticate; look up `(customer, checkoutKey)` before checking mutable cart state. Same canonical request returns existing order; changed payload conflicts. Prevent different keys buying the same revision twice. Re-evaluate quote and owned address; ensure saved snapshot matches accepted quote.
- Persist order ID, immutable delivery/item snapshots, totals, cart revision and RESERVING intent. Call `reserve` with stable order-derived key and canonical pack lines. Save reservation ID and actual deadline before AWAITING_PAYMENT. On uncertain response use `getByOrderId` and retry the same command. Define how terminal failure permits a fresh cart revision.
- **Accept:** competing last-unit orders produce one hold; duplicates produce one order. Crash after reserve recovers without a second hold. No payment on shortage or expiry.

### 5.3 Attempts and refunds | V54 core implemented; live provider deferred

[ADR 0026](../adr/0026-mock-payment-gateway.md): payment gateway contract, mock initiation/status and owner-scoped simulation endpoints. Verify simulation, timeout lookup, replay and refunds. No production provider, external callbacks or actual payment execution.

- **Approved:** [ADR 0020](../adr/0020-payment-attempts-refunds.md). INR prepaid UPI with automatic capture planned. Retry only before the reservation deadline. Zero totals skip provider calls. Full refunds only. Provider selection and network integration explicitly deferred by the user.
- **Implemented:** PaymentApi starts attempts, reads order-scoped state and requests full refunds. PaymentReconciliation handles trusted outcomes with delivery and business deduplication. Verify signatures in the future provider adapter before calling it. Browser return is never proof.
- **Deferred:** provider dispatch, authenticated callbacks, lookup for unknown operations, execution of pending refunds and sandbox tests. Order listens to capture and refund outcomes from 5.4.
- **Accept:** forged or mismatched callback, duplicate success with different delivery ID, failure after success, timeout after provider acceptance, duplicate refund and delayed result.

### 5.4 Confirmation, cancellation and recovery | V55 implemented; verification pending

[ADR 0021](../adr/0021-order-confirmation-recovery.md): customer cancel/history, payment terms validation, durable confirmation and cancellation intents, recovery and revision-specific cart completion. Operational investigation endpoints and provider integration are deferred. Paid checkout remains disabled.

| Observed facts | Order-owned action |
|---|---|
| Valid capture, payable order | Persist confirmation intent; call `confirm` with order and hold IDs. Only CONFIRMED permits order confirmation and `OrderConfirmed` publication. Complete purchased cart revision idempotently. |
| Capture after expiry, release or cancellation | Never recreate stock or dispatch. Track refund pending until reversal is confirmed. |
| Terminal payment failure, abandonment or permitted cancellation | Serialize against confirmation, stop new attempts, release matching hold with reason, reconcile uncertain capture and refund if paid. |
| Timeout or restart | Load payment and reservation facts, replay missing step with original key. Escalate unresolved mismatches with owner and age. |

Serialize by order revision and recheck after external steps. Recover a confirmed hold stranded before order commit. Track refunds separately from stock. Provide customer-owned status/history and scoped operational investigation.

**Phase 5 exit:** demonstrate success, last-unit race, abandonment, cancel versus capture, midnight expiry, late success, duplicate callback and restart. Reconcile order, charge, refund, hold and cart revision. No orphan confirmed hold or fulfillment fact for a rejected order.

## Phase 6 — Order execution

### 6.1 Pick authorization and tasks | V56–V57 targeted tests passed

[ADR 0022](../adr/0022-pick-authorization.md): confirmed orders produce store-scoped tasks with a 15-minute deadline. [ADR 0023](../adr/0023-pick-scan-verification.md): only the assigned keeper can inspect and verify packs. SCANNED requires every allocation. Shortage, expiry or ineligibility requires review. No physical posting, manager resolution or automatic release.

- **Decided:** existing order cancellation cutoff, first authorized keeper, no substitutions or partial delivery. Approve physical posting and bin capacity before removal.
- **Build:** consume `OrderConfirmed` once per order, create recoverable task, claim via order API and verify assigned store staff. Inventory exposes scoped confirmed allocations: SKU, batch, bin, quantity and expiry. Recheck before handling. Record scans with operation IDs.
- **Accept:** delayed event after cancellation, competing pickers, wrong store/bin/lot, expired confirmed lot and crash after claim. Freeze shortages; reconcile staged packs and quarantine/count discrepancies before release and refund.

### 6.2 Consume, pack and handoff | V58 and V59 targeted tests passed

[ADR 0024](../adr/0024-order-stock-consumption.md): SCANNED → POSTING → REMOVED. Inventory and store capacity share an approved transaction. Fulfillment retries uncertain outcomes with the same operation.

[ADR 0025](../adr/0025-package-ready-store-custody.md): pack a REMOVED task once, inspect its immutable contents, publish PackageReady and retain STORE custody. Delivery must backfill through ReadyPackageApi and recheck each package. No partner handoff is enabled. Manager resolution is still pending.

- **Build:** inventory owns idempotent consumption by order/hold and allocation. At physical removal lock and recheck allocations, decrease on-hand and reserved equally, post one movement per allocation and prevent later release. Extend reservation states, database checks, ledger and reconciliation together. Account for store bin capacity once using approved ownership and compensation rules.
- Fulfillment records pack identity, scan totals and custody. Publish `PackageReady` only after complete posting and packing. Failed pickup retains store custody. After posting, use inspected returns rather than releasing consumed stock.
- **Accept:** 5 on-hand and 2 reserved → consume 2 → 3 on-hand and 0 reserved. Replay changes nothing. Exercise multi-bin rollback, capacity update failure, crash after posting and repeated scans.

### 6.3 Delivery and failed handoff | V65 targeted tests passed; full V64 rerun pending

[ADR 0032](../adr/0032-delivery-attempts.md): one retry after an unavailable customer or unreachable address. Refusal or second failure routes the package back to its original store. No transfer back, automatic restock or refund yet.

[ADR 0031](../adr/0031-delivery-trip-and-proof.md): delivery derives PICKED_UP from fulfillment, starts IN_TRANSIT and accepts one matching customer proof for DELIVERED. Order status synchronization remains pending.

[ADR 0029](../adr/0029-manual-delivery-assignment.md): manual reassignment invalidates previous authority.

[ADR 0030](../adr/0030-two-party-package-pickup.md): a current active partner issues a five-minute proof. A different authorized store keeper confirms the label and proof. Fulfillment records one transfer; replay the original request after a lost response.

[ADR 0028](../adr/0028-delivery-partner-eligibility.md): ADMIN approves a manually verified active account for one store. Verify suspension, stale versions, concurrent approvals, role synchronization and store scope before assignment.

[ADR 0027](../adr/0027-delivery-intake.md): delivery consumes PackageReady and rechecks STORE custody through ReadyPackageApi for live events and startup recovery. No pickup authority is granted.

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
| 4.1 / 4.3 audit | Implemented; tests passing | V51, ADRs 0014 and 0016. Repeated shortening, null requests, consistent coverage projection, no-op priority protection and StoreOperationsApi.acceptingStoreIds. Phase 4 suites and ArchitectureTests passed on 2026-12-16 (81 tests). | Done; V50→V51 upgrade path remains pending. |
| 4.4 | Implemented; tests passing | ADR 0017. Live composition over existing owner APIs: catalog candidate cursor query, `CustomerIdentityApi`, `GET /api/v1/customer/search`, no migration. Phase 4 suites and ArchitectureTests passed on 2026-12-16 (81 tests). | Done. |
| 5.1 | Cart suite passed | V52, ADR 0018. User reported BUILD SUCCESS on 2026-12-16: 8 passed including 7 CartIntegrationTests, 0 skipped. | Fresh V52, V51 upgrade and module verification not separately evidenced. |
| 5.2 | Targeted tests passed | V53, ADR 0019. User reported BUILD SUCCESS on 2026-12-16: 17 tests passed, 0 skipped, including 7 OrderCheckoutIntegrationTests. | Fresh V53, V52 upgrade and real process restart not separately evidenced. |
| 5.3 | Targeted tests passed | V54, ADR 0020. After synchronizing the first-address test after lookup, user reported BUILD SUCCESS at 15:30 on 2026-12-16: 27 passed, 0 skipped, including 10 PaymentIntegrationTests. | Provider integration and separate migration checks pending. |
| 5.4 | Targeted tests passed | V55, ADR 0021. User reported BUILD SUCCESS on 2026-12-16 at 15:48:59: 36 passed, 0 skipped. | User explicitly deferred fresh V55, V54 upgrade, real restart and provider verification. Paid checkout stays disabled. |
| 6.1 V56 | Targeted tests passed | User reported BUILD SUCCESS at 16:04:35 on 2026-12-16: 44 passed, 0 skipped, after the order workflow test claim fix. | Separate migration and restart checks remain pending. |
| 6.1 V57 | Targeted tests passed | User reported BUILD SUCCESS at 16:20:08 on 2026-12-16: 50 passed, 0 skipped. | Separate migration and restart evidence pending. |
| 6.2 V58 | Targeted tests passed | User reported BUILD SUCCESS at 16:33:08 on 2026-12-16: 57 passed, 0 skipped. | Verify fresh V58, V57 upgrade, actual store capacity rollback and real process restart separately. |
| 6.2 V59 | Targeted tests passed | ADR 0025. User reported 21 PickTaskIntegrationTests passing in the V59/V60 run. | Fresh V59, V58 upgrade and manager review remain separate. |
| 6.3 V60 | Targeted tests passed | ADR 0027. User reported BUILD SUCCESS on 2026-12-16 at 17:02:14: 25 passed, zero failures, errors or skips. | Fresh V60, V59 upgrade and actual restart with backlog pending. |
| 6.3 V61 | Partner tests passed | ADR 0028. After replacing the interface mock with a spy, user reported BUILD SUCCESS on 2026-12-16 at 17:26:55: 4 PartnerAdminIntegrationTests passed, zero skips. | Combined rerun, separate migration checks and role retry evidence pending. |
| 6.3 V62 | Combined targeted tests passed | ADR 0029. User reported BUILD SUCCESS on 2026-12-16 at 17:36:40: 36 passed, zero failures, errors or skips. | Fresh V62 and V61 upgrade checks remain separate. |
| 6.3 V63 | Combined targeted tests passed | ADR 0030. User reported BUILD SUCCESS on 2026-12-16 at 17:56:56: 44 passed, zero failures, errors or skips. | Separate migration, real handoff and restart checks pending. |
| 6.3 V64 | Combined rerun pending | ADR 0031. The user reported 67 tests, 1 intake concurrency error, 0 failures or skips. After the intake conflict fix, concurrentBackfillAndLiveIntakeCreateOneReceipt passed in isolation at 18:14:53 on 2026-12-16. | Verify combined suites, fresh install, upgrade, real QR handoff and restart replay. |
| 6.3 V65 | Targeted tests passed | ADR 0032. User reported BUILD SUCCESS on 2026-12-16 at 18:26:32 +05:30: 16 passed, including 12 TripIntegrationTests; 0 failures, errors or skips. | Fresh V65, V64 upgrade, full combined rerun and process restart replay remain pending. |
| 6.3 V66 | Implemented; verification pending | ADR 0033. Two-party store return receipt, inspection with SALEABLE/DAMAGED/EXPIRED/MISSING, RETURN_IN restock, order RETURNED and full refund through the existing reconciliation workflow. V66 migration. Tests added, not executed. | Verify fresh V66 and V65 upgrade, module boundaries, return and refund suites before 6.4 notifications. |
| 6.4 V67 | Implemented; verification pending | ADR 0034. Transactional outbox with a log sender, ORDER_CONFIRMED/ORDER_READY/REFUND_COMPLETED milestones, recipient through order::api, dedup unique key, five-attempt backoff and 90-day retention. V67 migration. Tests added, not executed. | Verify fresh V67 and V66 upgrade, module boundaries, dedup replay, backoff/abandonment and retention. |

Append per session: `slice | status | approved decisions/ADR, changed paths, migration, contract, checks actually run and result | pending risks, next exact action`. Use sanitized traces for phase exits. Never record credentials or real customer data.
