# 0034 - Notification outbox and milestones

Accepted 2026-12-16. Phase 6.4, V67.

## Decisions

- Channel and provider: a persistent notification outbox with a pluggable sender. The MVP sender only logs. No SMS, email or push provider is selected yet; provider selection is deferred like the payment provider.
- Milestones: ORDER_CONFIRMED from OrderConfirmed, ORDER_READY from PackageReady and REFUND_COMPLETED from PaymentRefunded. DELIVERED, CANCELLED and RETURNED wait for their owner events instead of inventing facts.
- Consent: transactional messages only. Marketing and opt-out preferences are out of scope until a customer preference API exists.
- Recipient: resolved through order::api from the saved order snapshot. A request body never supplies a recipient.
- Delivery: one row per (order, milestone, recipient, channel). The insert uses ON CONFLICT DO NOTHING, so event replay and concurrent delivery cannot duplicate a message.
- Retry: at most five attempts with exponential backoff (1, 2, 4 and 8 minutes), then ABANDONED. Notification failures never block commerce.
- Retention: SENT and ABANDONED rows are purged after 90 days. Logs contain no recipient or personal data.

## Contract

No public HTTP contract. The module consumes order, fulfillment and payment events and writes only to notification.notification_message.

## Persistence and recovery

V67 creates the notification schema and outbox. A scheduled dispatcher sends due PENDING rows every 30 seconds. Spring Modulith's publication registry retries incomplete event consumption; the module also resubmits incomplete OrderConfirmed and PackageReady publications after five minutes.

## Pending

Verify fresh V67 and V66 upgrade, module boundaries, deduplication on replay, backoff and abandonment, and retention deletion.
