# ADR 0004 — Seller listings and purchase snapshots

## Decision

Seller owns commercial offers; Catalog owns SKU identity and availability. Seller depends on catalog::api and stores SKU IDs without a cross-module association or foreign key. One seller may offer a SKU once, including inactive and rejected offers. Other sellers can offer the same SKU independently. Seller SKU codes are supplier references, not global identifiers.

An eligible owner creates a draft. An administrator can submit a proposal directly on behalf of an eligible seller. Only an administrator other than the seller owner may approve a negotiated price. An active offer retains its approved INR price during review. A revision rejection leaves it active; deactivation cancels an outstanding revision. An administrator can reject or deactivate even when eligibility has lapsed.

## Consistency and handoff

Listing writes and purchase decisions acquire the seller lock before loading listings. The unique pair prevents duplicate offers. Expected listing versions protect stale reviews and quotes; each committed mutation records the resulting terms in the same transaction. A pending revision increments the version, so old quotes must be refreshed even if the approved price is unchanged.

Supplier comparisons are advisory. Warehouse must call SellerProcurementApi in the order creation transaction, before writing an order. The call validates current seller, KYC, bank, agreement, listing ownership, listing state, SKU, version, expected price and pack minimums. Catalog status is observed in one batch at preparation time; the seller lock does not freeze catalog changes. Reject the full command on a failed line. Retry only after refreshing invalid inputs.

The warehouse order owns a copy of the supplier identity, registered address, agreed payment and ownership terms, SKU and pack metadata, quantities, prices and amounts. Prices are per catalog pack. The subtotal is the sum of approved INR unit prices times pack counts, before any future tax or freight calculations. Consumer pricing is independent.

## Existing orders

Price changes, listing deactivation and agreement expiry leave accepted order snapshots intact. Suspension and discontinued SKUs block new purchases and require warehouse review of open orders. Never automatically reprice or cancel historical orders. Order creation, deduplication, manual review, receipts and stock movements belong to Phase 3.
