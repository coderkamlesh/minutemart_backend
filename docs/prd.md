# MinuteMart — 1-Page Product Requirements Document (PRD)

**Version:** 1.0 | **Date:** 2026-12-26 | **Status:** Approved

## 1. Problem Statement
Urban customers want daily groceries and essentials delivered reliably within **30 minutes**, but traditional local stores lack real-time inventory visibility—leading to frequent out-of-stock cancellations, expired items, and unpredictable delivery times.

**Product Vision:** MinuteMart is a quick-commerce platform that operates **owned inventory** across central warehouses and hyperlocal dark stores. By controlling stock from supplier intake to dark-store shelves and last-mile delivery, MinuteMart guarantees accurate availability and reliable 30-minute delivery.

## 2. Target Users & Core User Flows (v1 Scope)

| User | Core End-to-End Flow |
|---|---|
| **Customer (Shopper)** | Sign in via OTP → save delivery addresses → browse/search live available products and prices from the serviceable dark store → build a single-store cart → place an order using **Prepaid (UPI) or Cash on Delivery (COD)** → track order status and **live rider GPS location** → cancel before dispatch or receive a refund on failure/return. |
| **Seller (Supplier)** | Register business details, addresses, KYC documents, bank account, and procurement agreement → await admin approval → propose and manage product supply offers and pricing. |
| **Warehouse & Dark Store Staff** | Receive supplier shipments by batch and expiry → run quality inspection → put away verified stock into bins → transfer inventory from warehouse to dark stores and reconcile stock counts → pick and pack confirmed customer orders → hand over packages to assigned delivery partners → inspect returned packages. |
| **Delivery Partner** | Complete store-scoped onboarding and approval → accept assigned package at the dark store via two-party pickup handoff → share **live GPS location** during transit → collect **COD payment** (if applicable) and complete delivery with customer proof → return undelivered packages to the origin store. |
| **Admin** | Manage product catalog (categories, brands, products, SKUs, media), store-level pricing, automatic offers, postal serviceability, seller approvals, warehouses, dark stores, and staff/partner access. |

## 3. Core Business Rules & Constraints
- **30-Minute Delivery Promise:** Orders are fulfilled only from an open, serviceable dark store covering the customer's address.
- **Strict Inventory Accuracy:** Only quality-inspected, unexpired stock is sellable; stock is reserved on checkout so two customers cannot buy the last unit.
- **Controlled Supply:** Sellers cannot supply goods until KYC, bank details, and procurement terms are approved by an admin.
- **No Silent Order Changes:** Every confirmed order is fulfilled completely or cancelled/refunded—no partial deliveries or unapproved item substitutions.
- **Custody & Accountability:** Every physical handoff (supplier → warehouse → dark store → delivery partner → customer or return) is explicitly recorded.

## 4. Non-Goals (Explicitly Out of Scope for v1)
To prevent scope creep, the following are **deliberately excluded** from v1:
- **10-Minute Ultra-Fast SLA:** v1 targets a reliable 30-minute delivery window, not 10-minute delivery.
- **Promo Codes & Loyalty:** No coupon codes, referral credits, or loyalty point programs (only automatic store/item offers).
- **Automated Rider Dispatch & Route Optimization:** Riders are assigned manually per dark store; no algorithmic auto-dispatch or multi-stop route optimization.
- **Partial Deliveries & Substitutions:** No partial order fulfillment or picker-initiated item swaps.
- **Tax & Accounting Automation:** No automated GST invoice generation, supplier payout settlement engine, or external ERP integration.

## 5. Success Metrics
- **Delivery SLA:** ≥95% of confirmed orders delivered within 30 minutes.
- **Inventory Integrity:** 0% overselling on last-unit stock and 0 expired items dispatched.
- **Live Visibility:** Shoppers receive continuous order milestone updates and live rider location from pickup to doorstep.
- **Operational Traceability:** 100% of stock movements, COD collections, and returns are auditable end-to-end.
