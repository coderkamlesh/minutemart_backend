# MinuteMart development roadmap

**Resume here: Phase 3 → Warehouse → plan receiving locations and purchase orders.**

The foundation, catalog and storage have implementations. Seller onboarding, SKU listings and the procurement handoff are implemented. Verification remains pending. Continue with warehouse receiving locations and purchase orders.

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
| 3. Supply chain | `warehouse` → `store` → `inventory` | Planned | Receive a purchase order, move stock to a dark store and reconcile both locations without double counting. |
| 4. Product discovery | `pricing` → `promotion` → `serviceability` → `search` | Planned | An address resolves to an eligible store. Search shows available products with correct prices and offers. |
| 5. Commerce | `cart` → `order` → `payment` | Planned | Checkout reserves stock once. Payment success confirms the order; failure or expiry releases the reservation. |
| 6. Order execution | `fulfillment` → `delivery` → `notification` | Planned | A confirmed order is picked, packed, assigned, delivered and communicated without duplicate actions on retry. |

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

1. **Warehouse:** create receiving locations and purchase orders against eligible sellers. Cover partial, duplicate and rejected receipts.
2. **Store:** establish dark stores, operating status and replenishment destinations.
3. **Inventory:** record stock movements per SKU and location. Reconcile receipts, transfers, adjustments and replenishment. Define available versus reserved stock before checkout work.

Verify that retrying a receipt or transfer never creates extra stock. Concurrent allocations must not oversell the last unit.

## Phase 4 — Product discovery

1. **Pricing:** define selling price, currency, effective dates and location scope. Keep procurement cost distinct from customer price.
2. **Promotion:** define eligibility, discount precedence, validity and stacking rules.
3. **Serviceability:** map a customer location to an eligible operating store; handle no coverage and overlapping coverage.
4. **Search:** combine active catalog data, store availability and effective prices. Define how stale results are corrected.

Verify that an out-of-area address cannot order and that unavailable or unpublished products cannot be offered for checkout.

## Phase 5 — Commerce

1. **Cart:** scope items to the customer and selected store. Define quantity limits and behavior when the address or store changes.
2. **Order:** revalidate price and availability, reserve stock, snapshot items and delivery address, and make repeated checkout requests idempotent.
3. **Payment:** handle payment attempts, duplicate or late callbacks, expiry, cancellation and refunds. Define recovery when payment succeeds after a reservation expires.

Verify successful checkout, concurrent last-unit checkout, duplicate callbacks and abandoned checkout. Reconcile order, payment and stock states.

## Phase 6 — Order execution

1. **Fulfillment:** create a picking task for a confirmed order, handle shortages, pack and record handoff.
2. **Delivery:** assign a delivery partner, track progress and record completion or failed delivery.
3. **Notification:** send customer updates from completed business events. Define deduplication, retries and recovery. Add earlier notifications only when a specific use case needs them.

Verify the delivery timeline, failed handoff recovery and repeated event delivery without duplicate tasks or messages.

## Business flow and references

The phase order guides implementation. The diagrams describe business relationships, not Java package dependencies. Use module-owned data, IDs across boundaries and explicit, acyclic API or event contracts. Follow [project rules](../../AGENTS.md) for implementation and verification.

- [Six-phase reference](../%7B35483592-C7E6-4D88-B37A-E31992CCC41D%7D.png)
- [Business flow](../img.png) · [Entity relationships](../flow.svg) · [Module overview](../%7B2339D8D2-EE3B-46AA-925B-5C3563F0FEE8%7D.png)
