# MinuteMart development roadmap

**Resume here: verify V66 store returns and V67 notifications.**

Phase 4 suites and module boundaries passed on 2026-12-16 (81 tests). Latest migration: V67. Fresh and upgrade migration verification remains separate.

## How to use this plan

1. Start with **Resume here**. Work on the first unfinished item in the current phase.
2. Check the relevant module and any linked detailed plan. Write down unresolved business decisions before implementation. This roadmap does not approve schema, API or architecture changes.
3. After each slice, update its status, link its detailed plan if one exists, and move **Resume here** to the next action. Record verification separately, including any checks still pending.
4. Before marking a phase verified, demonstrate its exit scenario and record the evidence. Reopen earlier work only for a concrete gap.

**Status:** Implemented = source exists, verification pending. Next = immediate planning focus. Planned = no functional implementation identified. Verified = exit scenario and relevant checks passed. The initial inventory is based on source and migrations V1–V12, not test execution.

## Phase tracker

| Phase | Work in delivery order | Status | Exit scenario |
|---|---|---|---|
| 1. Foundation | `shared` → `identity` → `customer`; `storage` supports media | Implemented | A customer signs in, registers, manages their own address and profile, and cannot access another customer's private image. |
| 2. Product onboarding | `seller` → existing `catalog` → seller listings | Implemented · verification pending | An approved seller lists an existing SKU. An unauthorized seller cannot change that listing. |
| 3. Supply chain | `warehouse` → `store` → `inventory` | Implemented through 3.27 · tests passing | Receive a purchase order, move stock to a dark store and reconcile both locations without double counting. |
| 4. Product discovery | `pricing` → `promotion` → `serviceability` → `search` | 4.1–4.4 implemented · tests passing | An address resolves to an eligible store. Search shows available products with correct prices and offers. |
| 5. Commerce | `cart` → `order` → `payment` | 36 targeted tests passed · exit checks deferred | Mock checkout is available only in dev/test. Live payments remain disabled. |
| 6. Order execution | `fulfillment` → `delivery` → `notification` | 6.3 returns and 6.4 notifications implemented · verification pending | Store custody until authorized handoff. Return inspection, refund and notification outbox implemented. |

## Phase 1 — Foundation

| Module | Implemented scope |
|---|---|
| `shared` | Common responses, exceptions, value types and media delivery helpers |
| `identity` | OTP, authentication, roles, sessions and token lifecycle |
| `customer` | Registration, addresses, preferences, profile and private profile images |
| `storage` | Local and OCI object storage, upload lifecycle, retrieval, deletion and cleanup |

Existing detail: [Identity authentication](phase-1-identity-authentication.md) · [Customer delivery addresses](phase-2-customer-delivery-address.md) · [Media lifecycle](../adr/0001-managed-media-lifecycle.md) · [Optional catalog CDN](../adr/0002-optional-catalog-cdn.md).

The older detail files use their original feature numbering. Customer delivery addresses belong to Foundation in this six-phase roadmap. CDN deployment is optional and does not block seller work.

## Phase 2 — Product onboarding

**Already implemented:** catalog categories, brands, products, SKUs, attributes, barcodes, compliance and managed images. Reuse these records; a listing refers to a SKU by ID.

### Seller decisions

- **Procurement:** MinuteMart buys goods from suppliers and resells owned inventory. Specify when ownership transfers in the purchase terms before implementing goods receipt.
- **Onboarding:** suppliers register themselves. An admin reviews applications and approves or rejects them. Registration alone does not authorize supply.
- **Hybrid listings:** either the seller or MinuteMart procurement can propose a supply offer for an existing catalog SKU. MinuteMart controls final negotiated price and approval. Supply price is distinct from the consumer selling price.

### 2.1 — Registration draft (implemented, verification pending)

V13 enforces a single owner per seller and a single business per account. Use the authenticated account ID, never a client-supplied owner ID. Keep internal supplier staffing outside the platform. A draft is editable only by its owner and cannot receive purchase orders.

Existing accounts use their current JWT. New applicants exchange the OTP registration token once at `POST /api/v1/seller/registration/session` with `registrationToken` and optional `deviceId`. This completes identity registration and returns an access token and a refresh cookie. It grants neither customer nor approved seller privileges. If the response is lost, sign in again via OTP.

At `/api/v1/seller/registration` with the bearer token:

- POST business details to start or resume. Required: `legalName`, `displayName`, `sellerType`. Optional: `gstNumber`, `panNumber`, `contactEmail`, `contactPhone`. A replay returns the saved record without modifying it.
- GET returns the current registration or 404.
- PUT replaces the draft details using `version` and a nested `business` object. Missing optional values are cleared. Stale edits and edits outside DRAFT return 409.

Verification pending: seller registration integration tests, identity login/refresh and token replay, module boundaries and V13 migration.

Acceptance: a new supplier and an existing account can each start and resume a draft. Concurrent retries cannot create duplicate businesses for one account. Other accounts cannot read or edit the draft. An unapproved applicant cannot trade.

One listing per seller and SKU. Suspension blocks new purchases without rewriting offers or historical orders. See [ADR 0004](../adr/0004-seller-listings-and-procurement.md).

### 2.2 — Seller addresses (implemented, verification pending)

V14 stores owner-scoped addresses in `seller.seller_address`. Only DRAFT registrations allow writes. A draft may be saved without addresses. Submission calls `requireRegisteredAddressForSubmission` in its status-change transaction; a billing address alone is insufficient.

- `POST /api/v1/seller/addresses`: send `addressType`, `addressLine1`, optional `addressLine2`, `city`, `state`, six-digit Indian `postalCode` and optional `countryCode` (IN).
- `GET /api/v1/seller/addresses`: returns `addresses`, `registeredAddressId` and `effectiveBillingAddressId`. Billing resolves to the registered address when no billing row exists. Missing IDs are null.
- `GET`, `PUT` and `DELETE /api/v1/seller/addresses/{addressId}`: PUT accepts `version` and nested `address` details. The type cannot change. Stale versions return 409.
- `PATCH /api/v1/seller/addresses/{addressId}/default`: switches the default within its type. REGISTERED and BILLING each allow one row. PICKUP and RETURN allow multiple. The first is default; deleting it promotes the oldest remaining address of that type.

Verification pending: V14 migration, address unit and integration tests, ownership and concurrent first-address creation.

### 2.3 — Private KYC documents (implemented, verification pending)

V15 keeps seller document metadata and a private storage reference. File storage is separate from the seller transaction. One active document per type remains readable while a replacement is staged. Activation retires the previous document and resets review to PENDING. The scheduled reconciler handles interrupted publication and deletion. A delete also cancels any staged replacement for the same type.

- Owner: `PUT /api/v1/seller/documents/{documentType}` with multipart `file` and an application/json `metadata` part: `{"idempotencyKey":"unique-upload-key","documentNumber":"ABCDE1234F"}`. Reuse the key only for the same file and metadata. Optional `expiresAt` is an ISO-8601 instant. Use a fresh key when replacing a document.
- Supported files: JPEG, PNG and unencrypted PDF (1–20 pages), up to 5 MiB. PDF checks cover structure and disallowed features; they are not malware scanning. Downloads are private attachments, never CDN URLs.
- Owner: GET the collection, GET or DELETE `/{documentId}`, GET `/{documentId}/content`. Writes require DRAFT. Returned numbers are masked.
- Admin: `/api/v1/admin/sellers/{sellerId}/documents` supports GET list, GET `/{documentId}/content`, PATCH `/{documentId}/verify` and PATCH `/{documentId}/reject` with `{"reason":"Unreadable"}`. No self-review. A document can be reviewed once, during DRAFT or PENDING_VERIFICATION.
- Approval: require PAN_CARD and ADDRESS_PROOF. GST_CERTIFICATE must match registered GSTIN when present. Food suppliers need FSSAI_LICENSE with a 14-digit number and expiry. BUSINESS_REGISTRATION depends on business classification. CANCELLED_CHEQUE is available for bank verification.
- Approval uses the administrator's classification to determine conditional KYC requirements. Document verification alone does not grant seller approval.

Verification pending: V15, PDF and image validation, document policy, authorization, concurrent review and replacement cleanup tests.

### 2.4 — Seller bank account (implemented, verification pending)

V16 permits one bank account per seller. Every application profile, including local, requires `SELLER_BANK_ENCRYPTION_KEY`: standard Base64 encoding of 32 cryptographically random bytes. Generate it once per environment and store it in a secret manager. Keep it stable across deployments. Changing it without re-encrypting existing records makes them unreadable. The synthetic test key is for isolated test data only.

- Owner: `POST /api/v1/seller/bank-account` with `beneficiaryName`, `accountNumber` (6–20 digits as a string), `accountType` (SAVINGS or CURRENT) and `ifscCode`. GET returns only the masked number. PUT takes `bankAccountId`, `version` and nested `details` including the full number. DELETE requires `bankAccountId` and `version` query parameters. Only DRAFT sellers can write.
- Admin: `GET /api/v1/admin/sellers/{sellerId}/bank-account`. Check the beneficiary and IFSC against the verified cancelled cheque. PATCH `/verify` with `bankAccountId`, `version`, `documentId` and the number transcribed from the cheque in `accountNumber`. PATCH `/reject` with `bankAccountId`, `version` and a non-sensitive `reason`. No self-review.
- The number is encrypted with AES-256-GCM and a fresh nonce. Responses expose only the last four digits. Editing the account or retiring its cheque resets verification. A staged replacement blocks verification and approval until resolved.
- Phase 2.6 calls `SellerBankAccountService.requireVerifiedForApproval` alongside the KYC guard in the approval transaction. This rechecks the exact verified cheque, including expiry.

Verification pending: V16, key binding, authenticated encryption, masking, ownership, stale and concurrent edits, cheque retirement and admin review tests.

### 2.5 — Procurement agreements (implemented, verification pending)

V17 records commercial terms, a private PDF and authenticated decisions. All changes to an existing agreement require the latest `version` query parameter. A stale version returns a conflict. Agreement numbers are generated by the server.

- Admin: `/api/v1/admin/sellers/{sellerId}/agreements`. POST a draft; GET history or `/{id}`; PUT `/{id}` to revise terms. Example body: `{"paymentCycleDays":15,"paymentDueBasis":"GOODS_ACCEPTANCE","ownershipTransferPoint":"GOODS_ACCEPTANCE","effectiveFrom":"2027-01-01","effectiveUntil":"2027-12-31"}`. Payment cycles are 0–365 days. Alternative payment basis: INVOICE_RECEIPT. Alternative transfer point: GOODS_RECEIPT.
- PUT `/{id}/document` with multipart `file` (unencrypted PDF, 1–20 pages, 5 MiB maximum). GET the same path to download. Revising terms removes the previous PDF. Interrupted uploads and retired draft files are reconciled asynchronously. PATCH `/{id}/send` freezes terms and PDF. PATCH `/{id}/terminate` with `{"reason":"Mutual termination"}` ends an accepted, unexpired agreement. Owners cannot administer their own agreements.
- Owner: `/api/v1/seller/agreements`. GET history, `/{id}` or `/{id}/document`. Drafts are hidden. PATCH `/{id}/accept` or `/{id}/reject` (reason required for rejection). Portal acceptance records owner identity and time. Rejected terms require a new draft.
- Accepted periods cannot overlap for a seller. Dates are inclusive in Asia/Kolkata. An accepted future agreement becomes active on its start date. Termination preserves the original acceptance and PDF.
- Phase 2.6 calls `SellerAgreementService.requireActive` in the seller approval transaction alongside the KYC and bank checks. Future purchase orders must check eligibility at creation and snapshot the agreed terms and listing price.

Verification pending: V17, lifecycle, privacy, PDF cleanup, authorization and concurrent acceptance tests.

### 2.6 — Seller approval and status management (implemented, verification pending)

V18 adds administrator classification and lifecycle metadata to the seller. Status changes and the corresponding history entries commit together. Every PATCH below takes the current seller `version` query parameter. Reload the checklist after a conflict. Review decisions are restricted to administrators other than the owner.

- Owner base: `/api/v1/seller/registration`. GET `/checklist` or `/history`. PATCH `/submit` moves DRAFT to PENDING_VERIFICATION. PATCH `/reopen` moves REJECTED back to DRAFT for correction. Owner history excludes internal actor IDs.
- Submission needs the registered address, applicable unexpired documents including a cancelled cheque, bank details and no staged upload. Pending verification is allowed. Rejected mandatory documents or bank details must be corrected. Commercial agreements may be completed during review.
- Admin base: `/api/v1/admin/sellers`. GET the collection (optional `status`, `sellerType`, zero-based `page`, `size` 1–100). GET `/{sellerId}`, `/{sellerId}/checklist` or `/{sellerId}/history`.
- PATCH `/{sellerId}/classification` with `{"foodSupplier":false,"businessRegistrationRequired":false}` in DRAFT or PENDING_VERIFICATION. Null classification blocks approval. A change to legal name, seller type, PAN or GSTIN clears classification. Reject a submitted application if additional required documents are missing so the owner can reopen it.
- PATCH `/{sellerId}/approve` or `/{sellerId}/reject` for pending applications. PATCH `/{sellerId}/suspend` for an approved seller or `/{sellerId}/reactivate` for a suspended seller. Rejection and suspension require a body such as `{"reason":"Updated registration required"}`. Reactivation rechecks all eligibility conditions.
- Approval publishes a durable role grant request through the seller approval event. The owner needs a refreshed token after the grant. See [ADR 0003](../adr/0003-seller-approval-and-trading.md).
- Seller listing writes call `SellerTradingService.requireTradingOwner` for seller actions. Purchase decisions must call `SellerTradingApi.requireEligible` in the decision transaction. Expiry or termination can block trading independently of the stored status. Post-approval KYC renewal is a separate workflow; onboarding edits remain DRAFT-only.

Verification pending: V18, module boundaries, status history, role delivery and retry, authorization, eligibility and competing reviews.

### 2.7 — Seller SKU listings (implemented, verification pending)

V19 introduces one listing per seller and catalog SKU plus versioned decision history. Prices are positive INR amounts per catalog pack with at most two decimal places. Minimum quantity is a positive pack count, lead time is a nonnegative number of days. Listing changes use the current `version` query parameter; refresh on conflict.

- Owner: `/api/v1/seller/listings`. POST creates a DRAFT. GET the collection, `/{id}` or `/{id}/history`. PUT `/{id}` with just the terms object edits a draft or returns a rejected listing to draft. PATCH `/{id}/submit`, `/{id}/revise-price` or `/{id}/deactivate`. Writes require an eligible owner with the SELLER claim.
- Admin: `/api/v1/admin/sellers/{sellerId}/listings`. POST creates a PENDING_APPROVAL offer. GET the collection, `/{id}` or `/{id}/history`. PATCH `/{id}/approve`, `/{id}/reject`, `/{id}/deactivate` or `/{id}/reactivate`. Owners cannot administer their own offers.
- POST body: `{"skuId":"<uuid>","terms":{"sellerSkuCode":"PACK-1","proposedSupplyPrice":42.50,"minimumOrderQuantity":10,"leadTimeDays":2}}`. Price revision and approval take `{"supplyPrice":42.00}`. Rejection and deactivation require `{"reason":"..."}`.
- GET `/api/v1/admin/catalog/skus/{skuId}/suppliers` compares active offers from approved sellers by approved price, then lead time. Check `tradingEligible` for current supporting documents and agreement. Lists, comparisons and histories support zero-based `page` and `size` (1–100); listing collections also accept `status`.
- During a price review the listing stays ACTIVE. A rejection preserves its last approved price. Deactivation cancels an open revision. Reactivation restores the approved price, not the last proposal.

### 2.8 — Procurement handoff (implemented, verification pending)

Warehouse must call `seller::api` → `SellerProcurementApi.preparePurchase` in the transaction creating an order. Supply one seller and 1–500 distinct lines, each with listing ID, SKU ID, listing version, ordered pack quantity and expected unit price. The result contains immutable supplier, registered address, agreement and SKU snapshots plus line amounts and the INR subtotal. Persist these values on the order. Never rebuild historical amounts from live offers.

- Reject the whole purchase on stale terms, duplicate lines, foreign offers, ineligible seller, inactive listing or SKU, or insufficient quantity. No stock reservation or PO persistence occurs in this step.
- [ADR 0004](../adr/0004-seller-listings-and-procurement.md) defines suspension, catalog consistency and historical order handling.

Verification pending: V19, module boundaries, listing lifecycle, ownership, supplier comparison, price revision, eligibility, multi-line totals and stale purchase checks.

## Phase 3 — Supply chain

### 3.1 — Warehouse management (implemented, tests passing)

V20 creates `warehouse.warehouse`. All endpoints under `/api/v1/admin/warehouses` require ADMIN.

- POST with `{"code":"WH-AHM-001","details":{"name":"Ahmedabad Central","address":"Narol Industrial Area","city":"Ahmedabad","state":"Gujarat","postalCode":"382405","latitude":22.97,"longitude":72.59,"storageCapacityM3":1000}}`. Creates a DRAFT. Codes are uppercase, unique and immutable.
- GET the collection with optional `status`, zero-based `page` and `size` (1–100), or GET `/{id}`.
- PUT `/{id}?version=...` with the details object alone. PATCH `/{id}/activate` or `/{id}/deactivate` with the same version query parameter. DRAFT → ACTIVE ↔ INACTIVE. Stale versions, duplicate codes and invalid transitions return 409.
- Verify admin access, V20 validation, concurrent edits and status changes before marking verified.

### 3.2 — Warehouse zones and bins (implemented, tests passing)

- ADMIN zone collection: `/api/v1/admin/warehouses/{warehouseId}/zones`. POST `{"code":"COLD","details":{"name":"Cold room","storageType":"CHILLED"}}`. Use catalog storage types AMBIENT, CHILLED, FROZEN or DRY.
- ADMIN bin collection: append `/{zoneId}/bins`. POST `{"binCode":"C-01","details":{"capacityM3":12.5}}`.
- Both: GET collection (optional status, page and size) or GET `/{id}`. PUT `/{id}` accepts only the details object. PATCH `/{id}/activate` or `/{id}/deactivate`. Supply the current child version as a query parameter for PUT and PATCH.
- Codes are immutable and unique within the parent. DRAFT → ACTIVE ↔ INACTIVE. Activation requires active ancestors. Deactivating a parent preserves child statuses; future stock operations must check the full hierarchy.
- All bins count toward warehouse capacity regardless of status. V21 adds both tables. Verify parent scope, stale versions, duplicate codes, concurrent bin allocation and warehouse downsizing.

### 3.3 — Warehouse staff (implemented, tests passing)

V22 adds staff assignments and append-only version history. ADMIN routes under `/api/v1/admin/warehouses/{warehouseId}/staff`:

- POST `{"accountId":"<uuid>","designation":"RECEIVER"}` assigns an active account to an active warehouse. One assignment per account per warehouse. Reactivate an existing inactive assignment instead of creating a duplicate.
- GET the collection with optional `status`, `designation`, zero-based `page` and `size` (1–100). GET `/{id}` uses the assignment ID.
- PATCH `/{id}/designation` with `{"designation":"MANAGER"}` or PATCH `/{id}/activate` or `/{id}/deactivate`. Include the current assignment `version` query parameter. Deactivation remains available if the warehouse or account becomes inactive.
- MANAGER maps to WAREHOUSE_MANAGER. RECEIVER, QUALITY_INSPECTOR, STORE_KEEPER and DISPATCHER map to WAREHOUSE_STAFF. Refresh the token after asynchronous role synchronization. See [ADR 0005](../adr/0005-warehouse-staff-roles.md).
- Verify admin isolation, parent scope, stale versions, multi-warehouse role retention, last-assignment revocation, concurrent updates and replay before marking verified.

### 3.4 — Purchase orders (implemented, tests passing)

V23 adds purchase orders, line items and status history. ADMIN base: `/api/v1/admin/warehouses/{warehouseId}/purchase-orders`.

- POST issues an order for one seller and 1–500 distinct listings and SKUs. Provide a future delivery instant, quantities in packs and expected INR prices per pack. Example:

```json
{
  "idempotencyKey": "po-request-001",
  "sellerId": "<uuid>",
  "expectedDeliveryAt": "2027-01-20T10:00:00Z",
  "lines": [
    {"listingId": "<uuid>", "skuId": "<uuid>", "listingVersion": 2, "orderedQuantity": 100, "expectedUnitPrice": 28.00}
  ]
}
```

- A warehouse lock serializes issuance. New orders return 201. Replay with the same warehouse, key and ordered payload returns the current saved order (200) without repricing. Changed payload returns 409. Preserve line order on retries. Use a fresh key for a new purchase.
- Supplier, address, agreement, SKU and commercial terms are copied into typed snapshot columns per [ADR 0004](../adr/0004-seller-listings-and-procurement.md). Tax is deferred (zero); total equals subtotal. Issuance does not create stock.
- GET collection with optional `status`, `sellerId`, `page` (zero-based) and `size` (1–100). GET `/{id}` for snapshots and lines, or `/{id}/history` for newest-first changes including issuance.
- PATCH `/{id}/hold`, `/{id}/resume` or `/{id}/cancel` with current `version` query parameter. Hold and cancel require `{"reason":"..."}`. ISSUED ⇄ ON_HOLD; either can be cancelled. Resume checks the warehouse, seller and SKU eligibility without changing saved prices. Receiving transitions belong to the receipt workflow.
- Verify access, V23, concurrent retries, stale listings and versions, rollback on a failed line, and preserved snapshots after supplier changes.

### 3.5 — Goods receiving (implemented, tests passing)

V24 adds goods receipts and batch lines. Base: `/api/v1/warehouses/{warehouseId}`. ADMIN can read. Staff need a current role claim and an active account and assignment at the active warehouse. MANAGER, RECEIVER and QUALITY_INSPECTOR can read; only RECEIVER can post.

- GET `/purchase-orders/pending-receipt` lists ISSUED and PARTIALLY_RECEIVED orders with outstanding physical quantities, earliest expected delivery first. GET `/purchase-orders/{id}/receiving-summary` for line IDs and quantities in packs.
- POST `/goods-receipts` with 1–500 batch lines. Use one line per order item and batch in a receipt. SKU and receiver identity come from the saved order item and authenticated account.

```json
{
  "idempotencyKey": "delivery-001",
  "purchaseOrderId": "<uuid>",
  "lines": [
    {"purchaseOrderItemId": "<uuid>", "batchNumber": "B01", "manufacturedAt": "2026-12-01", "expiryDate": "2027-03-31", "receivedQuantity": 12}
  ]
}
```

- Manufacturing date is optional and cannot be in the future. Expiry is required for perishables, must follow manufacture and cannot precede the receipt date in Asia/Kolkata.
- A new receipt returns 201. Repeat the same warehouse, key and ordered payload for a retry (200); changing the payload with the same key returns 409. Use a new key for a distinct delivery.
- GET `/goods-receipts` with optional `status` and `purchaseOrderId`, GET `/goods-receipts/{id}` for batch details or GET `/purchase-orders/{id}/goods-receipts` for history. Lists support zero-based page and size 1–100.
- The warehouse lock serializes PO and receipt writes. The first GRN moves ISSUED to PARTIALLY_RECEIVED. Even a complete physical delivery stays there pending QC. Outstanding packs = ordered − (received − rejected) − credited; pending inspection cannot be received twice. Receipts start PENDING_INSPECTION with zero accepted and rejected quantities. No saleable stock is created.
- Verify V24, warehouse isolation, role changes, batch splits, concurrent retries, over-receipt rollback and full delivery pending QC.

### 3.6 — Quality inspection (implemented, tests passing)

V25 records a single final decision per receipt item. Base: `/api/v1/warehouses/{warehouseId}`. Receiving read permissions apply. Only an active QUALITY_INSPECTOR assigned to the active warehouse with WAREHOUSE_STAFF can submit decisions.

- GET `/quality-inspections/pending`: oldest PENDING_INSPECTION and PARTIALLY_INSPECTED receipts first; zero-based page and size 1–100.
- GET `/goods-receipts/{id}/inspection-summary`: receipt and batches. A null inspection means the batch still needs QC. Use the receipt item ID, not the PO line ID.
- POST `/goods-receipts/{id}/inspections` with 1–500 decisions. Example:

```json
{"lines":[{"goodsReceiptItemId":"<uuid>","acceptedQuantity":95,"rejectedQuantity":5,"rejectionReason":"Damaged seals"}]}
```

- Submit a subset of batches, but account for every pack in each submitted batch. Nonnegative accepted and rejected counts must sum to the received quantity. Rejected packs require a reason (max 500 characters). Expired packs cannot be accepted; expiry is inclusive in Asia/Kolkata.
- The server computes results and records the inspector and time. A successful submission returns 201 and the new decisions. A duplicate batch returns 409. Invalid or duplicate lines roll back the entire submission. GET `/goods-receipts/{id}/inspections` for history and GET `/quality-inspections/{id}` for a single inspection.
- A receipt remains PARTIALLY_INSPECTED while batches are outstanding. Final status is ACCEPTED, PARTIALLY_ACCEPTED or REJECTED across all packs. Rejections reopen the corresponding PO quantities. Only full acceptance of every order line moves the PO to RECEIVED. QC does not post inventory.
- Verify warehouse isolation, duplicate and concurrent submissions, expiry boundaries, rollback, multiple batches per SKU, replacement deliveries and PO completion before marking verified.

### 3.7 — Putaway and bin allocation (implemented, tests passing)

V26 adds optional outer packaging dimensions to catalog SKUs. Supply `packLengthCm`, `packWidthCm` and `packHeightCm` together as positive centimetres (up to three decimals). Omission preserves existing dimensions. Seller procurement copies these fields into the PO line. If missing, the first successful allocation captures the catalog dimensions for that order line. Once captured, changes to the SKU do not alter that line's volume.

V27 adds warehouse snapshot fields, receipt allocation counts, occupied bin volume and completed putaways. Base: `/api/v1/warehouses/{warehouseId}`. ADMIN can read. Active assigned MANAGER and STORE_KEEPER can read with the corresponding claim; only STORE_KEEPER can allocate.

- GET `/putaways/pending`: receipts with accepted, unexpired, unallocated packs. GET `/goods-receipts/{id}/putaway-summary` for batch balances, expiry and volume. A null pack volume requires catalog dimensions.
- GET `/putaways/eligible-bins?goodsReceiptId=...&goodsReceiptItemId=...` for active compatible bins and the maximum packs per bin, limited by unallocated quantity and free space. Volume in m³ = length × width × height in cm ÷ 1,000,000. Capacity is volumetric, not a geometric fit test.
- POST `/putaways` with 1–500 lines for one receipt. A batch may span bins. Combine quantities for the same receipt item and bin within one submission.

```json
{"goodsReceiptId":"<uuid>","idempotencyKey":"putaway-001","lines":[{"goodsReceiptItemId":"<uuid>","binId":"<uuid>","quantity":12}]}
```

- The warehouse lock serializes allocations, QC and layout changes. All lines commit together. Reuse the warehouse, key and ordered payload to replay (200 instead of 201); changed payload returns 409. Partial allocation leaves the remainder pending. Each submitted allocation is COMPLETED.
- GET `/putaways` with optional `goodsReceiptId`, GET `/putaways/{id}` for allocation lines. Collections accept zero-based page and size 1–100.
- Verify V26/V27, access, concurrent allocation, exact capacity, split batches, expiry, missing dimensions, replay and rollback before marking verified. Phase 3.9 deduplicates movements by completed putaway item. Future outbound moves must release occupied space using the saved volume, not current SKU dimensions.

### 3.8 — Supplier returns (implemented, tests passing)

V28 adds supplier returns, return items, replacement links and versioned history including credit entries. Base: `/api/v1/warehouses/{warehouseId}/supplier-returns`. ADMIN, assigned MANAGER, DISPATCHER and QUALITY_INSPECTOR can read. Staff operations require an active warehouse, account, assignment and matching role claim.

- GET `/pending` for returnable rejected batches. GET the collection with optional `status` and `goodsReceiptId`; both lists support zero-based page and size 1–100. GET `/{id}` for details and `/{id}/history` for newest-first changes.
- MANAGER: POST `{"goodsReceiptId":"<uuid>","idempotencyKey":"return-001","lines":[{"goodsReceiptItemId":"<uuid>","quantity":10,"reason":"Damaged seals"}]}`. Reserves rejected packs from one receipt. Submit 1–500 distinct lines. Returns 201, 200 on a matching ordered replay or 409 on conflicting key reuse.
- For subsequent writes supply the latest return `version` query parameter. MANAGER can PATCH `/{id}/cancel` with `{"reason":"..."}` before dispatch to release the packs. DISPATCHER can PATCH `/{id}/dispatch` to move READY_FOR_DISPATCH to DISPATCHED.
- MANAGER: POST `/{id}/replacements` with `{"supplierReturnItemId":"<uuid>","replacementReceiptItemId":"<uuid>","quantity":6}`. Use a later GRN received after dispatch, with accepted packs on the same PO line. Link each replacement batch once per return item. Further deliveries can cover the balance. Linking never counts stock a second time.
- ADMIN: POST `/{id}/credit-notes` with `{"supplierReturnItemId":"<uuid>","reference":"CN-001","quantity":4,"amount":112.00}`. Amount must equal packs times original INR unit cost. A reference is unique per return item after trimming and uppercasing. Credit only against still-outstanding PO quantities. Accounting and payment settlement are separate.
- Returns become RESOLVED when every line is covered by replacements, credits or both. A PO fully accepted by QC becomes RECEIVED. If any packs were credited, full coverage by accepted plus credited packs moves the PO to CLOSED. Original order quantities and amounts are preserved.
- Verify V28, authorization, concurrent reservations, cancellation, duplicate and cross-order links, mixed settlement, credit limits, rollback and both PO completion paths.

### 3.9 — Inventory handover (implemented, tests passing)

V29 adds inventory locations, lots, bin-level stock and stock movements. V30 marks published warehouse putaways. Every completed line publishes one GoodsPutAwayEvent. Inventory records on-hand packs asynchronously and blocks packs already expired at posting. Each putaway item can increment stock only once. See [ADR 0006](../adr/0006-warehouse-inventory-handover.md) for lot identity, concurrency, backfill and retry behavior.

Verify V29/V30 and module boundaries. Exercise old putaways, split bins, concurrent first deliveries, repeated and out-of-order events, expired batches and recovery after a failed posting. Check one movement per putaway item, stock totals per bin and no publication on rollback.

### 3.10 — Dark store management (implemented, tests passing)

V31 adds dark stores and operational history. ADMIN manages stores under `/api/v1/admin/stores`. See [Store phases 3.10–3.17](phase-3-store.md) for usage, decisions and pending checks.

### 3.11 — Store zones and bins (implemented, tests passing)

V32 adds store zones and bins, capacity checks and occupancy safeguards. See [Store layout](phase-3-store.md#311--zones-and-bins-v32-implemented-tests-passing).

### 3.12 — Store staff (implemented, tests passing)

V33 adds store staff assignments and versioned history. ADMIN manages the roster under `/api/v1/admin/stores/{storeId}/staff`. See [Store staff](phase-3-store.md#312--staff-v33-implemented-tests-passing) for role synchronization and checks.

### 3.13 — Store hours and order intake (implemented, tests passing)

V34 adds weekly schedules, date exceptions and audited order intake controls. See [Hours and controls](phase-3-store.md#313--hours-and-controls-v34-implemented-tests-passing) for examples and overnight rules.

### 3.14 — Store assortment (implemented, tests passing)

V35 adds store-specific SKU listings and replenishment thresholds. See [Store assortment](phase-3-store.md#314--assortment-v35-implemented-tests-passing) for eligibility rules and examples.

### 3.15 — Manual replenishment requests (implemented, tests passing)

V36 adds store manager drafts, SKU snapshots, submission, cancellation and status history. See [Manual requests](phase-3-store.md#315--manual-requests-v36-implemented-tests-passing) for the workflow and retry rules.

### 3.16 — Replenishment review (implemented, tests passing)

Assigned source warehouse managers review all lines in one decision. V36 already contains the decision fields and constraints. See [Review](phase-3-store.md#316--review-implemented-using-v36-tests-passing).

### 3.17 — Approved replenishment handover (Store producer implemented, tests passing)

The Store review transaction publishes positive approved lines using V36 snapshots. [ADR 0007](../adr/0007-store-inventory-replenishment.md) defines replay, recovery and transfer deduplication. The consumer and startup scan are implemented in Phase 3.20.

### 3.18 — Inventory locations and movement types (V37, implemented, tests passing)

Warehouse putaway and future store transfers use the same location resolver. The pair of location type and module-owned reference ID identifies one inventory location. Resolve the STORE destination lazily when creating its first transfer. Location creation does not create any stock.

| Movement | Reference | On-hand effect |
|---|---|---|
| PUTAWAY | PUTAWAY_ITEM | Add warehouse packs |
| TRANSFER_OUT | TRANSFER_DISPATCH_ITEM | Subtract dispatched source packs |
| TRANSFER_IN | TRANSFER_PUTAWAY_ITEM | Add physically placed destination packs (V43) |

Quantities are positive. Each reference identifies one physical posting to one stock row. Split allocations, partial receipts and multiple bins need distinct posting IDs, not the replenishment request ID. Transit is tracked separately on dispatched lines.

Verify V37 against V29 data, repeat and concurrent location resolution, equal reference UUIDs in different location types, invalid movement/reference combinations, duplicate references, signed movement tests and existing putaway replay.

### 3.19 — Inventory availability and expiry (V38, implemented, tests passing)

- `inventory::api` → `InventoryAvailabilityApi.warehouse(warehouseId, skuId)` or `store(storeId, skuId)` returns a StockAvailability in catalog packs. Pass a set of SKU IDs instead for an immutable map containing every requested ID. Use the owning module's UUID, not the inventory location ID. Missing locations and SKUs return zero. Reads never create locations.
- Availability sums on-hand minus reserved minus blocked for unexpired lots in that location. An expiry date is valid through the end of that day in Asia/Kolkata. Null expiry sorts last. This physical balance does not promise catalog eligibility, store opening, price or a reservation.
- The internal FEFO query uses the inventory location ID and SKU, excludes expired and exhausted rows, then orders by dated expiry first, batch ID and bin ID. Allocation must recheck expiry and free packs under lock before reserving.
- Every minute the reconciler attempts up to ten transactions of 250 balances, skipping locked rows. It sets blocked packs to on-hand minus reserved on expired lots. Reservations remain owned by their workflow; released expired packs are excluded immediately and picked up by a later scan. Expiry does not remove physical stock, free bin space or create a movement. V38 adds partial indexes for expiry and unblocked stock.
- Pending: V38, module boundaries, date and database tests, expiry at local midnight, concurrent posting and skip-locked recovery, repeated scans and reservation release.

### 3.20–3.23 — Stock transfers (implemented, tests passing)

V39 creates transfer demand, allocation and history. V40 adds dispatch and warehouse bin release. V41 tracks outstanding transit. V42 adds store receipts and discrepancy decisions. See [Transfer workflow](phase-3-transfers.md) and [ADR 0008](../adr/0008-stock-transfer-posting.md). Accepted quantities await store putaway.

### 3.24 — Store putaway (V43, implemented, tests passing)

[Split placement](phase-3-transfers.md#324--store-putaway-v43-tests-passing) and [atomic occupancy](../adr/0009-store-placement.md). Accepted packs are staged until physically placed.

### 3.25 — Physical counts and adjustments (V44, implemented, tests passing)

[Operations](phase-3-inventory-operations.md) · [ADR 0010](../adr/0010-stock-counts.md). Site-scoped counts, variance review, disposal and corrections.

### 3.26 — Automatic replenishment (V45, implemented, tests passing)

[ADR 0011](../adr/0011-replenishment-suggestions.md). Detect low stock and convert reviewed suggestions to existing drafts.

### 3.27 — Order holds and reconciliation (V46–V47, implemented, tests passing)

[ADR 0012](../adr/0012-order-reservations.md) · [ADR 0013](../adr/0013-inventory-reconciliation.md). Reserve, confirm, release, expire and compare physical balances to their source facts. Complete the [verification checklist](phase-3-inventory-operations.md#verification) before moving on.

## Phase 4 — Product discovery

### 4.1 — Store/SKU pricing (implemented, tests passing)

V48 adds pricing-owned store/SKU price intervals `[effective_from, effective_until)` with INR, two-decimal, tax-inclusive amounts, per-scope revisions, append-only history and concurrency serialization through `price_scope` row locks. Admin routes live under `/api/v1/admin/pricing/prices`; `PricingApi.findEffectivePrices(storeId, skuIds, asOf)` returns effective quotes or no entry for missing prices. See [ADR 0014](../adr/0014-store-sku-pricing.md). Phase 4 suites and `ArchitectureTests` passed on 2026-12-16 (81 tests), covering boundary switching, overlap concurrency, stale/end conflicts, authorization and lookup isolation. V50→V51 upgrade path remains pending.

### 4.2 — Promotion (implemented, tests passing)

V49 adds promotion-owned automatic per-line offers scoped to one `(storeId, skuId)` with `FLAT` (INR per pack) or `PERCENTAGE` (up to 100, optional `maxDiscount` cap per line) rules over `[effective_from, effective_until)`. Admin routes live under `/api/v1/admin/promotions` with schedule, list, get, history, end and disable operations. `PromotionApi.evaluate(storeId, lines, asOf)` returns the best single offer per line with rule, version, reason, base, discount and net. Highest discount wins and the lowest promotion UUID breaks ties; discount rounds once per line using HALF_UP and is clamped to the line base, allowing zero payable. See [ADR 0015](../adr/0015-promotion-rules.md). Phase 4 suites and `ArchitectureTests` passed on 2026-12-16 (81 tests), covering rounding/cap/tie cases, lifecycle concurrency, authorization and evaluation validation.

### 4.3 — Serviceability (implemented, tests passing)

V50 adds serviceability-owned India-only postal coverage: `coverage_scope` holds one revision anchor per `(countryCode, postalCode)` and `store_coverage` maps PINs to stores with priority 1–1000 and `ACTIVE`/`INACTIVE` status. `ServiceabilityApi.resolve(customerId, addressId)` validates address ownership and format, resolves the highest-ranked mapping whose store currently accepts orders, falls back to lower-ranked stores, and returns `SERVICEABLE`, `UNCOVERED`, `TEMPORARILY_CLOSED` or `INVALID_ADDRESS` with the coverage revision. Admin routes live under `/api/v1/admin/serviceability/coverage`. See [ADR 0016](../adr/0016-serviceability-coverage.md). Phase 4 suites and `ArchitectureTests` passed on 2026-12-16 (81 tests), covering priority and closed-store fallback, revision increments, duplicate/stale writes, authorization and paging.

**Audit follow-up:** V51 preserves repeated price shortenings. Coverage resolution reads rankings and revision together, batches intake checks and ignores unchanged priorities. Repeated shortening, stale writes, concurrent re-ranking, inactive scopes, real address ownership, UUID ties and closed-store fallback are covered by the 2026-12-16 pass; V50→V51 upgrade path remains pending.

### 4.4 — Search (implemented, tests passing)

Search is a read-only composition facade; it adds no tables, migration or index. [ADR 0017](../adr/0017-search-live-composition.md) defines the rules.

- `GET /api/v1/customer/search?addressId=&q=&cursor=&limit=` requires the CUSTOMER role. `addressId` is required; `limit` is 1–50 (default 20) and `q` is at most 100 characters.
- `CustomerIdentityApi.findActiveCustomerIdByAccountId` maps the JWT account to the active customer. `ServiceabilityApi.resolve` validates address ownership and returns the ranked accepting store.
- `INVALID_ADDRESS` returns 404; `UNCOVERED` and `TEMPORARILY_CLOSED` return 200 with the outcome, no items and no cursor.
- `CatalogSkuApi.findPublishedCandidates` returns published candidates ordered by product name and SKU ID with a per-item opaque cursor. Keyword matching covers product name, SKU name and SKU code.
- Each batch is filtered by store assortment, unexpired free packs, effective INR price and one-pack automatic offers at one quote time. Results include display, pack, store, available packs, base/discount/net amounts, price revision and promotion identity.
- The response cursor advances past the last examined candidate, so sparse pages neither loop nor skip. At most 250 candidates are examined per request. Cart and checkout must revalidate.

Verification: Phase 4 suites and `ArchitectureTests` passed on 2026-12-16 (81 tests). V50→V51 upgrade path remains pending.

Phase 4 discovery items:

1. **Pricing:** define selling price, currency, effective dates and location scope. Keep procurement cost distinct from customer price.
2. **Promotion:** define eligibility, discount precedence, validity and stacking rules.
3. **Serviceability:** map a customer location to an eligible operating store; handle no coverage and overlapping coverage.
4. **Search:** combine active catalog data, store availability and effective prices. Define how stale results are corrected.

Verify that an out-of-area address cannot order and that unavailable or unpublished products cannot be offered for checkout.

## Phase 5 — Commerce

### 5.1 — Cart and authoritative quote (V52, cart suite passed)

V52 adds `cart.cart` and `cart.cart_item` with one ACTIVE cart per customer, 30-day lazy expiry, 500-line limit and 1–99 packs per line. Customer routes under `/api/v1/customer/cart` provide owner-scoped read, address set/replace, add/set/remove/clear with `expectedRevision`. Quotes revalidate assortment, availability, price and offers live; invalid lines stay visible and block checkout. `CartApi.evaluateCheckout` and `CartApi.completeCheckout` expose fresh evaluation and conditional completion with revision and fingerprint checks. See [ADR 0018](../adr/0018-cart-authoritative-quote.md). On 2026-12-16 the reported run passed 8 tests (7 CartIntegrationTests). Fresh and upgrade paths and the identity of the eighth test were not shown.

### 5.2 — Order intent and reservation (V53, targeted tests passed)

Customer checkout persists one order per cart revision and replays identical requests by customer and checkout key. Inventory holds are recovered by order ID. See [ADR 0019](../adr/0019-order-intent-reservation.md). The 2026-12-16 targeted run passed all 17 tests including 7 OrderCheckoutIntegrationTests. Fresh and upgrade migrations still need separate evidence.

### 5.3 — Payment attempts and full refunds (V54, targeted tests passed)

[ADR 0020](../adr/0020-payment-attempts-refunds.md) covers payment attempts, duplicate captures and full refund requests. The 2026-12-16 rerun passed all 27 targeted tests, including 10 PaymentIntegrationTests. Live provider integration remains deferred. See [ADR 0026](../adr/0026-mock-payment-gateway.md) for mock checkout and simulation.

### 5.4 — Confirmation, cancellation and recovery (V55, targeted tests passed)

[ADR 0021](../adr/0021-order-confirmation-recovery.md) covers order decisions and recovery. The user reported 36 passing tests on 2026-12-16 and deferred fresh V55, V54 upgrade, real process restart and provider checks to proceed with 6.1. Paid checkout remains disabled.

1. **Cart:** scope items to the customer and selected store. Define quantity limits and behavior when the address or store changes.
2. **Order:** revalidate price and availability, reserve stock, snapshot items and delivery address, and make repeated checkout requests idempotent.
3. **Payment:** handle payment attempts, duplicate or late callbacks, expiry, cancellation and refunds. Define recovery when payment succeeds after a reservation expires.

Verify successful checkout, concurrent last-unit checkout, duplicate callbacks and abandoned checkout. Reconcile order, payment and stock states.

## Phase 6 — Order execution

### 6.1 — Pick tasks, scans and shortages (V56–V57, targeted tests passed)

[ADR 0022](../adr/0022-pick-authorization.md) covers task intake and claims. [ADR 0023](../adr/0023-pick-scan-verification.md) covers scan verification and shortage freezes. The 2026-12-16 targeted run passed 50 tests.

### 6.2 — Removal and packing (targeted tests passed)

[ADR 0024](../adr/0024-order-stock-consumption.md) covers stock removal and bin capacity. The user reported 57 passing tests on 2026-12-16. Actual store capacity rollback still needs separate evidence.

[ADR 0025](../adr/0025-package-ready-store-custody.md) covers sealing and store custody. The V59/V60 run passed 25 tests on 2026-12-16. Manager review and physical custody transfer remain pending.

### 6.3 — V65 targeted tests passed; full V64 rerun pending

On 2026-12-16, the V65 targeted run passed all 16 tests, including 12 TripIntegrationTests. No failures, errors or skips.

[ADR 0032](../adr/0032-delivery-attempts.md) covers a single retry, customer refusal and routing to the original store. Partner custody continues until receipt.

[ADR 0029](../adr/0029-manual-delivery-assignment.md) covers assignment and immutable receipts. The combined V62 run passed 36 tests on 2026-12-16.

[ADR 0030](../adr/0030-two-party-package-pickup.md) covers time-limited partner proof, store keeper confirmation and custody transfer. The V63 combined run passed 44 tests on 2026-12-16.

[ADR 0031](../adr/0031-delivery-trip-and-proof.md) covers pickup-based progress, scoped destination access, customer QR tokens and idempotent delivery completion.

[ADR 0028](../adr/0028-delivery-partner-eligibility.md) covers ADMIN approval, suspension and role synchronization for one store per account.

[ADR 0027](../adr/0027-delivery-intake.md) covers PackageReady processing and startup backfill. Custody stays with the store. Partner assignment and pickup remain planned.

### Remaining Phase 6 workflow

1. **Fulfillment:** create a picking task for a confirmed order, handle shortages, pack and record handoff.
2. **Delivery:** assign a delivery partner, track progress and record completion or failed delivery.
3. **Notification:** send customer updates from completed business events. Define deduplication, retries and recovery. Add earlier notifications only when a specific use case needs them.

Verify the delivery timeline, failed handoff recovery and repeated event delivery without duplicate tasks or messages.

## Business flow and references

The phase order guides implementation. The diagrams describe business relationships, not Java package dependencies. Use module-owned data, IDs across boundaries and explicit, acyclic API or event contracts. Follow [project rules](../../AGENTS.md) for implementation and verification.

- [Six-phase reference](../%7B35483592-C7E6-4D88-B37A-E31992CCC41D%7D.png)
- [Business flow](../img.png) · [Entity relationships](../flow.svg) · [Module overview](../%7B2339D8D2-EE3B-46AA-925B-5C3563F0FEE8%7D.png)
