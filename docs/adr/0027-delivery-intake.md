# 0027 — Delivery package intake

Accepted 2026-12-16. Phase 6.3, V60.

Delivery stores one receipt per sealed package and order. PackageReady supplies
the lookup ID. ReadyPackageApi.ready supplies the current STORE custody snapshot.
Skip absent packages. Store only package ID, order ID, store ID, total packs and
first receipt time. No customer data, partner authorization or custody change.

The event listener retries incomplete PackageReady publications older than five
minutes every five minutes. Startup also scans readyAfter from a null cursor to
an empty page to recover packages sealed before listener registration. Advance
by the last listed UUID even when a package fails the custody check. New IDs
behind the cursor are covered by live events or the next restart.

Each startup insert commits independently. Concurrent attempts for one package
preserve the first receipt. A different package for the same order violates the
unique order constraint and requires investigation. Startup failures propagate;
after repair, restart to replay from the beginning. Full scans add startup cost.

Intake is historical evidence. Any future assignment or pickup must recheck
eligibility and custody with fulfillment.
