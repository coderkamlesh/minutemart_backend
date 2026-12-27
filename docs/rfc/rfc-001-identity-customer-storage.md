# RFC-001: Identity, Customer Profiles & Managed Media

**Date:** 2026-12-27 | **Status:** IMPLEMENTED  
**Modules:** `shared`, `identity`, `customer`, `storage` | **Related ADRs:** [0001](../adr/0001-managed-media-lifecycle.md), [0002](../adr/0002-optional-catalog-cdn.md)

## 1. Problem Statement
Quick-commerce shoppers and internal operators need passwordless mobile authentication with strong session revocation, owner-scoped profile and Indian delivery address management, and safe private/public image storage without holding database transactions open during file I/O.

## 2. Non-Goals
- Email/password login or third-party OAuth (Google/Apple sign-in).
- Multi-country phone/postal validation (India 10-digit mobile and 6-digit postal code only).
- Antivirus/malware scanning beyond strict image re-encoding and dimension/size caps.

## 3. Data Model & Migrations
- **Flyway Migrations:** `V1` (Spring Modulith `event_publication`), `V2`, `V4` (`identity` schema: accounts, roles, OTP challenges with request IP, refresh sessions), `V3`, `V5`, `V6`, `V11` (`customer` schema: profiles, addresses, preferences, managed profile images), `V9`, `V12` (`storage` schema: object lifecycle and retired attempt rechecks).
- **Key Constraints & Indexes:** Unique active mobile per account, HMAC-hashed OTP storage, single-use refresh token family tracking, max 15 addresses per customer, owner-scoped upload idempotency keys, and retired-key tombstones.

## 4. API Contract
- **Auth (`/api/v1/identity/auth`):** `POST /otp/request`, `POST /otp/verify`, `POST /refresh`, `POST /logout`, `POST /logout-all`.
  - Access JWT (10m TTL) returned in JSON envelope (in-memory only); refresh token set as `HttpOnly`, `SameSite=Lax`, `Secure` cookie (`mm_refresh`, 14d TTL).
- **Customer (`/api/v1/customer`):** `POST /registration/complete` (consumes 10m single-use `registrationToken`), `GET/PUT /profile`, `PUT/DELETE /profile/image`, `GET/PUT /preferences`, and `/addresses` CRUD + default switch.
- **Handled Error Codes:** `400` validation failure, `401` expired/revoked token, `403` role/ownership mismatch, `404` missing or foreign private media, `409` idempotency payload mismatch or concurrent conflict, `429` OTP rate limit.

## 5. Concurrency & Failure Modes
- **Refresh Token Replay:** Refresh tokens are strictly single-use; replaying a rotated token revokes the entire session family and forces re-login.
- **OTP Abuse:** Per-number cooldown (60s), hourly cap (5), per-IP hourly cap (20), and max 5 verification attempts.
- **Media Upload Crashes:** Storage metadata is reserved before writing bytes outside the DB transaction; publication commits under owner row lock. A background reconciler publishes ready staged uploads, abandons stale stages, and retries durable deletes.

## 6. Trade-offs & Rollout / Rollback
- **Trade-offs:** Chosen single-use `HttpOnly` refresh cookies + short-lived JWTs over long-lived `localStorage` tokens to prevent XSS token theft; chosen local/OCI pluggable object storage with re-encoding over raw client file passthrough.
- **Rollout & Rollback:** Forward-only schema migrations (`V1–V12`); `STORAGE_BACKEND` and optional `MEDIA_CDN_ENABLED` switch behavior via environment variables without rebuilding the Docker image.
