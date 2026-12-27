# RFC-004: Discovery, Store Pricing, Promotions & Authoritative Cart

**Date:** 2026-12-27 | **Status:** IMPLEMENTED  
**Modules:** `pricing`, `promotion`, `serviceability`, `search`, `cart` | **Related ADRs:** [0014](../adr/0014-store-sku-pricing.md)–[0018](../adr/0018-cart-authoritative-quote.md)

## 1. Problem Statement
Shoppers must only see products that are currently stocked, priced, and deliverable from an open dark store serving their saved address, and their cart must compute an authoritative server-side quote that detects price, offer, address, or stock drift before checkout.

## 2. Non-Goals
- Coupon/promo codes, per-user usage quotas, or multi-promotion stacking.
- Dedicated search infrastructure (Elasticsearch/OpenSearch) or ML ranking.
- Reserving inventory while items sit in a cart (stock is only reserved at checkout).

## 3. Data Model & Migrations
- **Flyway Migrations:** `V48`, `V51` (`pricing`: store-SKU `[start, end)` price intervals in INR, tax-inclusive), `V49` (`promotion`: automatic store/SKU flat or percentage rules), `V50` (`serviceability`: India postal code → prioritized store coverage mappings), `V52` (`cart`: one active single-store cart per customer with revision tracking).
- **Key Constraints & Indexes:** Non-overlapping active price intervals per `(store_id, sku_id)`, priority + `store_id` tie-breaking on postal coverage, single active cart per customer, and one line per SKU per cart.

## 4. API Contract
- **Admin:** `/api/v1/admin/pricing`, `/api/v1/admin/promotions`, `/api/v1/admin/serviceability/coverage`.
- **Shopper Search:** `GET /api/v1/customer/search` — resolves owned address → fetches bounded catalog cursor candidates → batch-checks assortment, unexpired free packs, active store price, and best one-pack offer.
- **Shopper Cart (`/api/v1/customer/cart`):** Read, set address, add/set/remove item, clear (all writes require expected `revision`). Returns server totals, invalid line reasons, and a `quoteFingerprint` covering revision, address, store, quantities, price/offer revisions, and currency.
- **Module API:** `CartApi` exposes fresh checkout evaluation and revision-conditional cart completion.
- **Handled Error Codes:** `400` invalid postal code or negative discount, `404` foreign/deleted address, `409` stale cart revision or overlapping price interval, `422` unserviceable address or closed store.

## 5. Concurrency & Failure Modes
- **Overlapping Price Writes:** Concurrent interval scheduling is serialized so two active prices for the same `(store_id, sku_id)` can never overlap.
- **Deterministic Promo Tie-Break:** Best saving per line wins; equal savings break ties deterministically by lowest `promotionId` UUID. Previews are strictly side-effect-free.
- **Store Closure Fallback:** If the highest-priority store is closed, serviceability resolves to the next open store; populated carts never silently reroute without explicit shopper confirmation.
- **Stale Cart Completion:** Completing an older cart revision at checkout cannot wipe newer edits added concurrently.

## 6. Trade-offs & Rollout / Rollback
- **Trade-offs:** Chosen bounded live composition for search (`ADR 0017`) over a separate search index to avoid sync lag and extra infra in v1; trades minor multi-module read fan-out for 100% live price/stock accuracy.
- **Rollout & Rollback:** Migrations `V48–V52` are additive; `search` requires no schema of its own.
