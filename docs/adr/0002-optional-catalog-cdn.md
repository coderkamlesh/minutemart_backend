# ADR 0002: Optional CDN for public catalog images

Status: Accepted. Updates the delivery policy in ADR 0001.

## Decision

Keep a single private storage origin. The catalog serves public SKU images,
category images and brand logos through its existing visibility checks. An
optional CDN proxies these endpoints. Customer profile images stay on the
authenticated API and use private, no-store responses. External URLs remain
unchanged. No storage credentials or object keys are exposed to the CDN.

The API returns relative managed paths in direct mode. CDN mode prepends a
configured HTTPS origin at response mapping time, including nested SKU images.
The database never stores this origin. Updates accept an exact echo of the
current relative path or its configured CDN URL. Clients must refresh stale
edit forms after an origin change.

Category and brand paths contain the attachment ID. SKU image paths contain
the image row ID. Replacing content must always allocate a new ID; never
overwrite bytes at a published URL. Versioned paths avoid stale replacements
but do not revoke cached copies. After deletion or unpublishing, the origin
rejects new reads; cached copies may remain accessible until expiry. Purge
affected CDN URLs for urgent removals. Browser copies cannot be recalled.

## Deployment

Local profile: direct delivery and no caching by default. For other profiles,
set all three variables explicitly, even when using local disk storage:

```properties
MEDIA_CDN_ENABLED=false
MEDIA_BROWSER_CACHE_TTL=0s
MEDIA_SHARED_CACHE_TTL=0s
```

Resolve relative paths against the API origin in the UI. For OCI, create a
private Standard bucket (for example, minutemart-media), grant the backend
identity only the object operations it needs, and configure the existing
storage settings. Example for an OCI compute instance with an authorized
instance principal:

```properties
STORAGE_BACKEND=oci
STORAGE_OCI_REGION=ap-hyderabad-1
STORAGE_OCI_NAMESPACE=<object-storage-namespace>
STORAGE_OCI_BUCKET=minutemart-media
STORAGE_OCI_AUTH_MODE=instance-principal
```

Keep the required upload limit, lease, pending and cleanup durations configured.
Verify upload and retrieval in direct mode before switching delivery.

## Cloudflare rollout

1. Add a proxied DNS record for the CDN host pointing to the API ingress,
   not the bucket. Install a matching origin certificate and use Full (strict).
2. At ingress, restrict that host to GET/HEAD for the three public route
   patterns below. Route them to the existing catalog controller. Reject
   other requests on this host; keep the API host available separately.
   - /api/v1/catalog/_managed-media/skus/{skuId}/images/{imageId}
   - /api/v1/catalog/_managed-media/categories/{categoryId}/{mediaId}
   - /api/v1/catalog/_managed-media/brands/{brandId}/{mediaId}
3. Make only these extensionless routes eligible for caching. Bypass requests
   with authorization or cookies. Respect origin cache headers, never cache
   errors, and do not override no-store. Retain the full path in the cache key.
4. Enable delivery and restart the application:

```properties
MEDIA_CDN_ENABLED=true
MEDIA_CDN_BASE_URL=https://cdn.example.org
MEDIA_BROWSER_CACHE_TTL=1h
MEDIA_SHARED_CACHE_TTL=24h
```

Use the actual HTTPS origin without a path. TTLs are independent of URL
rewriting; setting both to zero disables caching. The example permits up to
24 hours of shared caching. Choose shorter TTLs where visibility changes often.

5. Check a catalog response, fetch the same image twice through the CDN and
   inspect cache status and Cache-Control. Confirm profile URLs remain relative
   and require authentication. Verify missing images and unauthorized requests
   are not cached. Replace an image and confirm its path changes.

Rollback: restore the three direct-mode values, restart and purge cached
catalog URLs if needed. No database migration or object move is required.
