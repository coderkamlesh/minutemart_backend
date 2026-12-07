# Identity Authentication — Frontend API Handoff

Base URL (local): `http://localhost:8080`

## Response Envelope

Every API response uses a consistent JSON envelope:

```json
{
  "status": true,
  "data": {},
  "message": "Human-readable message.",
  "errorCode": null
}
```

On failure, `status` is `false`, `data` is `null`, and `errorCode` contains a stable machine-readable code.

## Frontend Integration Rules

- **Access token storage:** Store `accessToken` in memory only (React state, store, or module variable). Never store it in `localStorage` or `sessionStorage`.
- **Sending access tokens:** Attach `Authorization: Bearer <accessToken>` on all protected business APIs and `POST /api/v1/identity/auth/logout-all`.
- **Refresh cookie:** The refresh token is managed via an `HttpOnly`, `SameSite=Lax` cookie (`mm_refresh`, path `/api/v1/identity/auth`). JavaScript cannot read it.
- **Browser credentials:** Send `credentials: "include"` (Fetch) or `withCredentials: true` (Axios) on:
  - `POST /api/v1/identity/auth/otp/verify`
  - `POST /api/v1/customer/registration/complete`
  - `POST /api/v1/identity/auth/refresh`
  - `POST /api/v1/identity/auth/logout`
  - `POST /api/v1/identity/auth/logout-all`
- **Page reload recovery:** On app boot, call `POST /api/v1/identity/auth/refresh` with `credentials: "include"` to obtain a fresh in-memory `accessToken`.
- **Single-flight refresh coordination:** Refresh tokens are strictly single-use. Never send parallel `/refresh` requests from the same tab (deduplicate concurrent `401` retries behind a single shared refresh promise, and coordinate across tabs using `BroadcastChannel` or Web Locks where available). Replaying a rotated token revokes the entire session family and forces re-login.
- **Registration token:** When `/otp/verify` returns `status: "REGISTRATION_REQUIRED"`, keep `registrationToken` in memory only and submit it to `POST /api/v1/customer/registration/complete`. It expires in 10 minutes and cannot be used as a Bearer token.

## Authentication Flow

```mermaid
flowchart TD
    A[POST /api/v1/identity/auth/otp/request] --> B[POST /api/v1/identity/auth/otp/verify]
    B --> C{Is status AUTHENTICATED?}
    C -- Yes --> D[Store accessToken in memory and cookie set by server]
    C -- No, REGISTRATION_REQUIRED --> E[Collect firstName, lastName, dateOfBirth]
    E --> F[POST /api/v1/customer/registration/complete]
    F --> D
    D --> G[Call protected APIs with Authorization Bearer header]
    G --> H{Access token expired 401?}
    H -- Yes --> I[POST /api/v1/identity/auth/refresh with credentials include]
    I --> G
```

---

### 1. Request Mobile OTP

`POST /api/v1/identity/auth/otp/request` — Request a 6-digit OTP for a 10-digit Indian mobile number. (Auth: Public)

**Dummy request**

- **Example URL:** `POST /api/v1/identity/auth/otp/request`
- **Headers:**

  ```http
  Accept: application/json
  Content-Type: application/json
  ```

- **Request body:**

  ```json
  {
    "mobileNumber": "9876543210"
  }
  ```

**Dummy response (202 Accepted)**

```json
{
  "status": true,
  "data": {
    "challengeId": "5d8c2f34-8d2e-4f4c-9a19-2b9f0e4f7c11",
    "expiresAt": "2026-12-07T10:35:00Z",
    "retryAfterSeconds": 60
  },
  "message": "OTP requested successfully.",
  "errorCode": null
}
```

---

### 2. Verify Mobile OTP

`POST /api/v1/identity/auth/otp/verify` — Verify the OTP challenge. Returns either an authenticated session (with `Set-Cookie: mm_refresh`) or a registration-required token for new customers. (Auth: Public)

**Dummy request**

- **Example URL:** `POST /api/v1/identity/auth/otp/verify`
- **Headers:**

  ```http
  Accept: application/json
  Content-Type: application/json
  ```

- **Request body:**

  ```json
  {
    "challengeId": "5d8c2f34-8d2e-4f4c-9a19-2b9f0e4f7c11",
    "otp": "482910",
    "deviceId": "web-chrome-macos-01"
  }
  ```

**Dummy response — Existing Registered User (200 OK)**

Response also sets `Set-Cookie: mm_refresh=...; Path=/api/v1/identity/auth; HttpOnly; SameSite=Lax` and `Cache-Control: no-store`.

```json
{
  "status": true,
  "data": {
    "status": "AUTHENTICATED",
    "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJtaW51dGVtYXJ0LWlkZW50aXR5IiwiYXVkIjpbIm1pbnV0ZW1hcnQtYXBpIl0sInN1YiI6IjAwMDAwMDAwLTAwMDAtMDAwMC0wMDAwLTAwMDAwMDAwMDAwMiIsInJvbGVzIjpbIkNVU1RPTUVSIl19.signature",
    "tokenType": "Bearer",
    "expiresInSeconds": 600,
    "accountId": "00000000-0000-0000-0000-000000000002"
  },
  "message": "Authentication successful.",
  "errorCode": null
}
```

**Dummy response — New / Incomplete User (200 OK)**

No refresh cookie is issued until registration is completed.

```json
{
  "status": true,
  "data": {
    "status": "REGISTRATION_REQUIRED",
    "registrationToken": "reg_7f8b2a1c9d4e6f01a2b3c4d5e6f7a8b9c0d1e2f3a4b5c6d7",
    "registrationTokenExpiresAt": "2026-12-07T10:40:00Z"
  },
  "message": "OTP verified. Registration is required.",
  "errorCode": null
}
```

---

### 3. Refresh Access Token

`POST /api/v1/identity/auth/refresh` — Rotate the HttpOnly refresh cookie and issue a fresh short-lived access token. (Auth: `mm_refresh` HttpOnly Cookie + allowed `Origin` header)

**Dummy request**

- **Example URL:** `POST /api/v1/identity/auth/refresh`
- **Headers:**

  ```http
  Accept: application/json
  Origin: http://localhost:3000
  ```

  *(Browser automatically attaches the `Origin` header and `mm_refresh` cookie when `credentials: "include"` is set.)*

**Dummy response (200 OK)**

Response rotates `Set-Cookie: mm_refresh=...` and sets `Cache-Control: no-store`.

```json
{
  "status": true,
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJtaW51dGVtYXJ0LWlkZW50aXR5IiwiYXVkIjpbIm1pbnV0ZW1hcnQtYXBpIl0sInN1YiI6IjAwMDAwMDAwLTAwMDAtMDAwMC0wMDAwLTAwMDAwMDAwMDAwMiIsInJvbGVzIjpbIkNVU1RPTUVSIl19.new-signature",
    "tokenType": "Bearer",
    "expiresInSeconds": 600,
    "accountId": "00000000-0000-0000-0000-000000000002"
  },
  "message": "Access token refreshed successfully.",
  "errorCode": null
}
```

---

### 4. Logout Current Session

`POST /api/v1/identity/auth/logout` — Revoke the current session family and clear the `mm_refresh` cookie. Does not require a valid access token. (Auth: `mm_refresh` HttpOnly Cookie + allowed `Origin` header)

**Dummy request**

- **Example URL:** `POST /api/v1/identity/auth/logout`
- **Headers:**

  ```http
  Accept: application/json
  Origin: http://localhost:3000
  ```

**Dummy response (200 OK)**

Response clears `mm_refresh` via `Set-Cookie` (`Max-Age=0`). Clear the in-memory `accessToken` on the client immediately.

```json
{
  "status": true,
  "data": null,
  "message": "Logged out successfully.",
  "errorCode": null
}
```

---

### 5. Logout All Sessions

`POST /api/v1/identity/auth/logout-all` — Revoke all active refresh sessions for the authenticated account across all devices and clear the current browser cookie. (Auth: Bearer Token)

**Dummy request**

- **Example URL:** `POST /api/v1/identity/auth/logout-all`
- **Headers:**

  ```http
  Accept: application/json
  Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...
  ```

**Dummy response (200 OK)**

```json
{
  "status": true,
  "data": null,
  "message": "Logged out from all sessions successfully.",
  "errorCode": null
}
```

---

## Error Codes

| HTTP Status | `errorCode` | Meaning & Frontend Action |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Invalid payload fields (e.g. mobile format, 6-digit OTP). Show inline validation error. |
| `400` | `MALFORMED_REQUEST` | Invalid JSON syntax. |
| `400` | `INVALID_PHONE_NUMBER` | Mobile number is not a valid 10-digit Indian number. |
| `401` | `UNAUTHORIZED` | Missing or expired Bearer access token. Attempt single-flight `/refresh`, else redirect to login. |
| `401` | `INVALID_OTP` | Wrong, expired, consumed, or max-attempts-exceeded OTP. Prompt user to retry or re-request OTP. |
| `401` | `INVALID_REFRESH_TOKEN` | Refresh session expired, revoked, or replayed. Clear in-memory token and redirect to login. |
| `401` | `INVALID_REGISTRATION_TOKEN` | Registration token expired or already used. Restart OTP flow. |
| `403` | `FORBIDDEN` | Missing/untrusted `Origin` on cookie routes, or insufficient role permissions. |
| `403` | `ACCOUNT_UNAVAILABLE` | Account is blocked or deleted. |
| `429` | `OTP_COOLDOWN_ACTIVE` | Resend cooldown active. Disable resend button using `Retry-After` header. |
| `429` | `OTP_RATE_LIMIT_EXCEEDED` | Hourly OTP request limit reached. |
| `503` | `OTP_DELIVERY_FAILED` | Temporary OTP delivery failure. Allow user to retry. |

## Local / Demo Seed Accounts

Available when the backend runs with `local` or `dev` profile:

| Mobile Number | Fixed OTP | Role |
|---|---|---|
| `9999999999` | `999999` | `ADMIN` |
| `9999999998` | `888888` | `WAREHOUSE_MANAGER` |
| `9999999997` | `777777` | `WAREHOUSE_STAFF` |
| `9999999996` | `666666` | `STORE_MANAGER` |
| `9999999995` | `555555` | `STORE_STAFF` |
| `9999999994` | `444444` | `SELLER` |
| `9999999993` | `333333` | `DELIVERY_PARTNER` |
| `9999999992` | `222222` | `CUSTOMER` |
