# Managed media lifecycle

## Decision

Catalog owns SKU images, category images and brand logos; customer owns profile
images. Storage owns private object bytes and object state. Owners reference
storage through scoped `storage::api` contracts, never tables or provider keys.
No new dependency, module, cross-schema foreign key or cross-module write
transaction is introduced.

An upload reserves storage metadata, commits an owner-local `STAGED` attachment,
writes bytes outside a database transaction, then publishes under the owner's
row lock. Publishing a replacement atomically retires its predecessor. An owner
reconciler publishes staged `READY` objects after a crash, abandons stale
stages, and retries durable deletion intents. Clear and legacy URL replacement
cancel outstanding stages, preventing delayed publication from resurrecting
an image.

Upload keys are scoped to the owner. Reusing a key with different original
bytes or canonical image metadata conflicts; retired keys cannot be reused.
Legacy external URLs are never downloaded by the backend. Existing response
fields contain either their external URL or an API-origin-relative managed URL.
Only an exact echo of the current managed URL is accepted by legacy updates.
Other reserved managed URLs, including encoded aliases, are rejected.

## HTTP contract

- `POST /api/v1/admin/catalog/skus/{skuId}/images`: existing JSON unchanged;
  multipart adds `file` plus a JSON `metadata` part containing `idempotencyKey`,
  optional `altText`, `displayOrder`, `isPrimary`.
- `PUT /api/v1/admin/catalog/categories/{categoryId}/image` and
  `PUT /api/v1/admin/catalog/brands/{brandId}/logo`: multipart `file` and
  `idempotencyKey` form field. The corresponding `DELETE` clears the slot.
- Existing SKU-image `DELETE` unlinks both managed and legacy images.
- `PUT /api/v1/customer/profile/image`: multipart `file`, `idempotencyKey`;
  corresponding `DELETE` clears the authenticated customer's image.
- Catalog managed URLs are anonymously readable only while currently attached
  to an active category/brand or active SKU and product. Avatar URLs require
  the owning customer's bearer token and an active profile. Stale, mismatched,
  or missing attachments return 404.

Reads return verified MIME, `nosniff` and `no-store`. The response resource opens
its stream lazily after another attachment authorization check; the response
writer closes it. Consumers resolve relative URLs against the API origin.
Avatars require an authenticated fetch rather than an unauthenticated image URL.

## Limits and consequences

Only decodable JPEG/PNG is accepted. Input and re-encoded output are bounded to
5 MiB, each dimension to 4,096 pixels, and total pixels to four million.
Re-encoding removes client metadata; filenames and declared MIME are ignored.
The multipart request cap is 6 MiB.

Unlink is immediate; physical deletion is eventually consistent. A cancelled
write may finish after an initial successful delete, so storage retains
retired-key tombstones for uncertain attempts and periodically rechecks them
even after a successful delete. Completed READY writes use normal deletion.
Tombstone pruning requires a proven upper bound on late writes and is
intentionally not implemented. This trades recurring delete calls and retained
metadata for recovery without assuming exactly-once execution.

The fake backend is in-memory and does not retain content across restarts.
Tests are provided for unit, HTTP/security and persistence/concurrency behavior;
execution remains a separate user verification step.

`ManagedMediaIntegrationTests` requires `MEDIA_TEST_DB_URL`,
`MEDIA_TEST_DB_USERNAME` and `MEDIA_TEST_DB_PASSWORD` for a dedicated PostgreSQL
database with migration permissions. These have no application-database
fallback. Never point this suite at a shared development or production database:
its global recovery jobs intentionally operate on all due media in its database.
