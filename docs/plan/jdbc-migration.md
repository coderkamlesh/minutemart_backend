# Named-parameter JDBC migration — phases A and B

**Implemented; runtime verification pending.** Scope: production and test Java sources through Phase 4.4. No new dependencies, Flyway migrations or external API changes.

## A — replace JdbcClient

Scanned 842 production and 84 test Java files before migration. Converted 101 SQL call sites across 21 files. Named parameters are bound with MapSqlParameterSource, including nullable audit fields and cursors. Single-row, optional-row and list queries retain distinct cardinality handling.

- inventory: `StockAuditRepository`, `InventoryInspection`, `ReconciliationService`, `StockAuditService`, `BalanceChecks`, `IncomingStock`, `OrderAllocations`, `OrderExpiryScan`, `OrderReservationService`, `PhysicalCounts`, `StockCorrections`, `StorePutawayService`, `SuggestionService`
- store: `StoreDemandService`, `StoreStockService`
- warehouse: `WarehouseStockService`
- Test fixtures: `PricingIntegrationTests`, `PromotionIntegrationTests`, `AddressCoverageIntegrationTests`, `ServiceabilityIntegrationTests`, `OrderReservationIntegrationTests`.

## B — selective query migration

| Owner | JDBC query components | Scope |
|---|---|---|
| Catalog | CatalogCandidateQueries, SkuMediaQueries | Published search keyset and primary image in one statement; managed SKU visibility checks |
| Inventory | StockQueries, DispatchQueries, TransferExpiryQueries | Availability, FEFO, transfer lots, dispatched volume, outstanding transit with pagination, expired claims |
| Pricing | PriceScheduleQueries | Maximum revision and overlap count in one statement under the scope lock |
| Seller | AgreementQueries | Exactly one currently accepted agreement per candidate |
| Serviceability | CoverageQueries | Scope revision and active ranked stores, including inactive-only coverage |
| Store | StoreCapacityQueries, StoreStorageQueries | Allocated capacity and usable storage types |
| Warehouse | WarehouseCapacityQueries, PutawayQueries | Allocated capacity, putaway count and immutable handover snapshots |

JPA remains responsible for managed entities, persistence, locks, basic lookups and entity paging. In particular, expiry locking still returns managed stock rows. Search composes owner APIs; it does not read their schemas. Customer, identity, promotion and storage had no additional complex report projections to move. Existing plain JdbcTemplate fixture utilities are separate from the JdbcClient replacement.

Flush pending changes before dependent JDBC reads in the same transaction. In particular, the transfer lifecycle flush precedes dispatch totals, and warehouse lines are flushed before event reconstruction. FEFO is advisory; still recheck balances under lock.

## Verification handoff

From the backend root, run `.\mvnw.cmd test` with the project's test database configured. No build or tests were executed during migration.

- Verify module boundaries, repository initialization and the full suite.
- Check cursor continuation for same-name SKUs and managed media; price schedule overlap, adjacency and revision; coverage with no active stores.
- Check concurrent reservations, release and immediate availability, count corrections, FEFO retry, transit totals on empty pages and warehouse handover replay.
- Check empty/null capacity, missing and duplicate agreements, nullable audit fields, rollback and stale version conflicts.
