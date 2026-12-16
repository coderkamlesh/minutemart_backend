# 0033 - Store return receipt, inspection and refund

Accepted 2026-12-16. Phase 6.3-6.4, V66.

## Decisions

- A package in RETURN_PENDING stays in partner custody until a two-party store receipt, mirroring the outbound pickup (ADR 0030). The assigned active partner issues a five-minute return proof; a different authorized store keeper confirms the package label and proof. Fulfillment records the receipt once; delivery records one RETURN trip operation and closes the trip as RETURNED.
- Store inspection decides every packed pack: SALEABLE, DAMAGED, EXPIRED or MISSING. A package item may be split across outcomes as long as the quantities sum to its packed quantity. SALEABLE packs are restocked through inventory; the other outcomes create no saleable stock. Only a store manager can decide MISSING, so a missing pack cannot be written off silently.
- The order is informed synchronously through order::api after the inspection commits its lines. The order moves to RETURNED and the existing reconciliation workflow requests a full refund of the accepted capture. Free orders have no capture and need no refund. Partial refunds remain unsupported (ADR 0020).
- Fulfillment keeps its existing dependency direction: it already consumes order contracts, so order must not listen to fulfillment events. The synchronous call matches the existing pick claim handover.

## Contracts

Partner: POST /api/v1/delivery/me/assignments/{assignmentId}/return-proof. Requires the assigned active partner, DELIVERY_PARTNER claim and a RETURN_PENDING trip.

Store keeper: POST /api/v1/stores/{storeId}/packages/{packageId}/return with
{"operationId":"<uuid>","assignmentId":"<uuid>","proof":"<five-minute proof>"}.

Store inspection: POST /api/v1/stores/{storeId}/packages/{packageId}/return-inspection with
{"operationId":"<uuid>","lines":[{"packageItemId":"<uuid>","outcome":"SALEABLE","binId":"<uuid>","quantity":10}]}.
The request must decide every pack exactly once. Replaying the same operation returns the saved receipt; a changed request conflicts.

## Persistence and recovery

V66 adds delivery.return_proof, fulfillment.package_return and fulfillment.package_return_item, allows the RETURNED trip state and RETURN operation, adds inventory movement RETURN_IN referenced by PACKAGE_RETURN_ITEM and adds the order RETURNED state with returned_at.

The assignment intake lock serializes the return receipt with other delivery writes. Restocking locks the stock row, rejects expired batches, posts one movement per inspection line and adjusts store bin occupancy in the same transaction. A replayed inspection line finds its movement and does not restock twice. Refund retries reuse the order-scoped operation key; payment deduplicates by capture.

## Pending

Verify fresh V66 and a V65 upgrade, module boundaries, concurrent return receipt, inspection replay, expired batch rejection, bin capacity rollback, refund completion and free-order handling. Bin storage-type compatibility for returned packs is not enforced yet.
