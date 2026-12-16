# 0025 — Sealed packages and store custody

Accepted 2026-12-16. V59, Phase 6.2.

## Packing

POST /api/v1/stores/{storeId}/pick-tasks/{taskId}/pack accepts operationId
(UUID) and packageCode (case-sensitive, stripped of surrounding whitespace,
1–100 characters). The active assigned store keeper must have a REMOVED task.
The task remains REMOVED after packing. A package row means sealing is complete.
There is one package per task and order. Operation IDs and labels are globally
unique. Replaying the same task, actor, operation and label returns the saved
receipt. Changed requests or duplicate labels return 409. Wrong staff or store
scope returns 403 or 404. The receipt contains packageId, packageCode, orderId,
totalPacks, custody and packedAt.

Lock the task, aggregate verified scans by allocation, SKU, batch and bin, and
compare the pack count with the final SCANNED receipt. Reject missing, conflicting
or incomplete evidence. Save immutable package contents, packer and time with
STORE custody. Publish PackageReady only on creation within that transaction.
The package ID identifies the event outcome. No second stock posting occurs.

## Inspection and delivery intake

GET /api/v1/stores/{storeId}/packages/{packageId} returns the receipt and contents
to active assigned store keepers and store managers. No customer address, payment
details or partner credentials appear in the delivery intake API or event.

ReadyPackageApi.ready rechecks store custody. readyAfter returns up to 100 records
in UUID order, excluding the cursor. Start at null and repeat sweeps for new IDs
before the cursor. Delivery must deduplicate by package ID and recheck eligibility.
Historical publications without a delivery listener cannot supply the backlog.

Custody remains with the store until authenticated partner pickup is approved
and implemented in 6.3. Manager review and shortage resolution are still pending.
