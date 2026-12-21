# ADR 0012 — Order stock holds

Inventory owns an all-or-nothing FEFO hold for a single store and order. A unique order ID and store/key plus canonical SKU quantities identify retries. Lock the reservation, validate store intake and assortment, then recheck each balance under lock. Reserve changes only reserved packs. A shortage rolls back all lines. Confirm and release require matching order and hold IDs.

Active holds expire at fifteen minutes or batch expiry, whichever comes first. Lookup and commands enforce expiry under the same lock as the minute scan. A late confirmation returns EXPIRED, never a successful confirmation. Confirmed holds survive timeout and are released only by explicit cancellation or a future fulfillment operation. Release of expired lots blocks remaining physical packs. No sale, payment, picking or stock deduction is implied.
