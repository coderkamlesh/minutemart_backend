# ADR 0017 — Live search composition

Search is a read-only discovery facade. It stores no catalog copy, price, stock or offer index. Each request resolves the caller's active customer, resolves the owned address to one accepting store through `ServiceabilityApi`, then composes purchasable results from the owner APIs in one bounded loop.

`CatalogSkuApi.findPublishedCandidates` is the only candidate source. Catalog owns the query over published products and active SKUs, ordered by product name and SKU ID, and returns `SkuCandidate` items each carrying an opaque cursor that resumes after that item. Keyword matching is a case-insensitive contains over product name, SKU name and SKU code with `!` escaping for `%`, `_` and `!`. Search never enumerates catalog tables itself.

For each examined batch, Search intersects `StoreAssortmentApi.eligibleSkuIds`, reads unexpired free packs from `InventoryAvailabilityApi.store`, resolves effective INR prices from `PricingApi.findEffectivePrices` at one quote instant, and evaluates one-pack automatic offers through `PromotionApi.evaluate`. Only items with an assortment entry, positive free packs and an effective price are returned; out-of-stock and unpriced SKUs are hidden. No result reserves stock.

The cursor returned to the client is the cursor of the last examined candidate, not the last returned item, so a sparse page never loops and never skips an eligible candidate when the page limit fills. Over-fetch is bounded: 50 candidates per catalog page and at most 250 examined candidates per request. `hasMore` is false only when catalog is exhausted; otherwise `nextCursor` resumes the scan.

Responses carry the quote time and per-item price revision, promotion ID and promotion version. `Cache-Control: no-store` is set because results depend on the caller's address and live data. Cart and checkout must revalidate price, offer and availability; search is not a quote and holds nothing.
