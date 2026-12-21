# ADR 0014 — Store/SKU consumer pricing

Pricing owns store/SKU pack prices in `pricing.sku_price` as `[effective_from, effective_until)` intervals with an optional open end. Amounts are positive INR with two decimals and tax-inclusive; procurement cost stays in Warehouse and Seller. Rows are immutable except shortening `effective_until`; each schedule gets a monotonic revision per `(store_id, sku_id)` and append-only `sku_price_history` records SCHEDULED and ENDED snapshots. Store and SKU existence is validated through module APIs; consumers check catalog and store status themselves.

Every write transaction locks the matching `pricing.price_scope` anchor row before overlap checks and inserts, so simultaneous overlapping schedules cannot both commit. `end` only shortens an existing end and checks the optimistic version. Reads are side-effect-free batch lookups at the supplied instant; missing prices mean unavailable, with no fallback. Admin access is role-protected; no events or fallback tables are introduced.

V51 replaces the per-action uniqueness rule with one SCHEDULED row per price and one ENDED row per distinct shortened deadline. Each successful shortening requires the current version and appends a snapshot. Equal or later deadlines remain conflicts. The price revision identifies the schedule, not its edit count.
