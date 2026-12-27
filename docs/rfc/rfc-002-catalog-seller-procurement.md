# RFC-002: Catalog, Seller Onboarding & Procurement Listings

**Date:** 2026-12-27 | **Status:** IMPLEMENTED  
**Modules:** `catalog`, `seller`, `storage` | **Related ADRs:** [0003](../adr/0003-seller-approval-and-trading.md), [0004](../adr/0004-seller-listings-and-procurement.md)

## 1. Problem Statement
MinuteMart buys goods from suppliers and resells owned inventory. It needs a centrally controlled product/SKU catalog and a gated supplier onboarding workflow (KYC, encrypted bank verification, commercial agreements, admin approval) before any seller can propose supply offers or receive purchase orders.

## 2. Non-Goals
- Direct seller-to-consumer marketplace shipping.
- Multi-user supplier staff accounts (single owner per seller account in v1).
- Automated GST invoicing or supplier payout settlement engine.

## 3. Data Model & Migrations
- **Flyway Migrations:** `V7`, `V8`, `V10`, `V26` (`catalog` schema: categories, brands, products, SKUs, barcodes, attributes, compliance, managed images, pack dimensions), `V13–V19` (`seller` schema: registration, addresses, private KYC documents, AES-256-GCM encrypted bank account, procurement agreements, approval lifecycle/history, SKU listings/history).
- **Key Constraints & Indexes:** One seller business per account (`V13`), one active KYC document per type, one bank account per seller, non-overlapping accepted agreement periods (Asia/Kolkata), and one listing per `(seller_id, sku_id)`.

## 4. API Contract
- **Catalog:** Public reads (`GET /api/v1/catalog/...`) and Admin CRUD (`/api/v1/admin/catalog/...` for categories, brands, products, SKUs, images, barcodes, attributes, compliance).
- **Seller Owner:** `POST /api/v1/seller/registration/session`, `/api/v1/seller/registration` (`POST/GET/PUT`, `/submit`, `/reopen`, `/checklist`, `/history`), `/addresses`, `/documents/{type}`, `/bank-account`, `/agreements`, `/listings`.
- **Admin Seller Ops:** `/api/v1/admin/sellers/{sellerId}` (`/classification`, `/approve`, `/reject`, `/suspend`, `/reactivate`, `/documents`, `/bank-account`, `/agreements`, `/listings`) and `GET /api/v1/admin/catalog/skus/{skuId}/suppliers`.
- **Module API:** `SellerProcurementApi.preparePurchase` returns immutable supplier, address, agreement, and SKU price snapshots for PO creation.
- **Handled Error Codes:** `400` invalid KYC/PDF/dimensions, `403` self-review or unapproved seller, `409` stale `version`, overlapping agreement, or non-DRAFT write.

## 5. Concurrency & Failure Modes
- **Optimistic Concurrency:** All seller draft, address, bank, agreement, approval, and listing mutations require the current `version` query parameter; competing reviews/edits return `409 Conflict`.
- **No Self-Review:** Admins cannot review their own seller documents, bank accounts, agreements, or listings.
- **Role Sync & Encryption:** Approval publishes a durable role grant event to `identity` (retried by Modulith). Bank account numbers are encrypted at rest with AES-256-GCM (`SELLER_BANK_ENCRYPTION_KEY`) and masked in all API responses.

## 6. Trade-offs & Rollout / Rollback
- **Trade-offs:** Chosen immutable snapshot handoff (`preparePurchase`) over live foreign keys from POs to seller tables so historical purchase orders never drift when a seller is suspended or revises prices.
- **Rollout & Rollback:** Keep `SELLER_BANK_ENCRYPTION_KEY` stable across deployments (rotating without re-encryption breaks decryption); schema migrations `V7–V19, V26` are additive and rollback-safe.
