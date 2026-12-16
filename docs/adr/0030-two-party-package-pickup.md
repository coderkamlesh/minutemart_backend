# 0030 — Two-party pickup and custody transfer

Accepted 2026-12-16. Phase 6.3, V63.

## Contract

- GET /api/v1/delivery/me/assignments returns assignmentId, packageId, storeId
  and totalPacks for the authenticated active partner's current STORE packages.
  No label, address or payment data is included.
- POST /api/v1/delivery/me/assignments/{assignmentId}/pickup-proof requires
  the assigned active DELIVERY_PARTNER. The response contains assignmentId,
  proof and expiresAt. The random UUID proof expires after five minutes.
  Issue again to replace a lost proof. Only the SHA-256 digest and expiry
  are kept against the assignment. Never log the proof or put it in a URL.
- POST /api/v1/stores/{storeId}/packages/{packageId}/pickup accepts transferId,
  assignmentId, proof and packageCode. An active store keeper checks the
  physical label and the proof shown by the partner. The two accounts must
  differ. Label comparison is case-sensitive after stripping outer whitespace.
  Return transferId, packageId, assignmentId, partnerId, handedOverBy and
  pickedUpAt. All three endpoints return 200 with private no-store responses.

## Authorization and transactions

Delivery checks keeper access through StoreStockApi. Proof issuance,
confirmation and reassignment serialize on the package intake row. Recheck
the assignment after locking. The identity account lock serializes partner
eligibility with suspension. Issuance writes only delivery data.

Confirmation validates the digest under the intake lock. Delivery passes
verified assignment details and expiry to fulfillment through PackagePickupApi.
Fulfillment locks the scoped package and checks the label, custody and expiry
before committing STORE to PARTNER with the receipt on the same row. The
confirmation transaction writes only fulfillment data. Unique transfer and
assignment IDs prevent reuse. No stock change or delivery completion occurs.

## Replay and recovery

After a lost acknowledgement, retry the exact request with the original
transfer ID. The authenticated keeper, package, current assignment, partner,
label and proof must still match. A completed receipt is recoverable after
proof expiry or partner suspension. Replay grants no new authority. A changed
transfer cannot replace a completed receipt. The historical packing receipt
retains STORE; package details show current custody.

A denied keeper, self-handoff, invalid proof or suspended partner cannot
start a transfer. Reassignment invalidates prior proofs. A failed confirmation
leaves custody unchanged. If no receipt exists and the proof has expired,
obtain a fresh proof. Successful pickup removes the package from ready lookup.
The partner list currently rechecks custody per assignment, so query cost
grows with the number of assignments retained per partner.

## Verification

Run delivery proof and fulfillment custody tests, module verification, fresh
V63 and V62 upgrade checks. Exercise a real two-account handoff and replay the
same transfer across a process restart before considering pickup verified.
