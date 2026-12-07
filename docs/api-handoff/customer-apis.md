# Customer Onboarding — Frontend API Handoff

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

---

### 1. Complete Customer Registration

`POST /api/v1/customer/registration/complete` — Complete required profile details for a newly OTP-verified customer and issue initial access and refresh tokens. (Auth: Public, requires single-use `registrationToken` from `/api/v1/identity/auth/otp/verify`)

**Dummy request**

- **Example URL:** `POST /api/v1/customer/registration/complete`
- **Headers:**

  ```http
  Accept: application/json
  Content-Type: application/json
  ```

  *(Set `credentials: "include"` in browser requests so the server's `Set-Cookie: mm_refresh` header is stored.)*

- **Request body:**

  ```json
  {
    "registrationToken": "reg_7f8b2a1c9d4e6f01a2b3c4d5e6f7a8b9c0d1e2f3a4b5c6d7",
    "firstName": "Aarav",
    "lastName": "Sharma",
    "dateOfBirth": "1998-05-14",
    "deviceId": "web-chrome-macos-01"
  }
  ```

  - `registrationToken` (string, required): Single-use token returned by `/api/v1/identity/auth/otp/verify`.
  - `firstName` (string, required, max 100 chars): Customer first name.
  - `lastName` (string, optional, max 100 chars): Customer last name.
  - `dateOfBirth` (string, required, `YYYY-MM-DD`, past or present): Calendar date of birth.
  - `deviceId` (string, optional, max 255 chars): Client device identifier.

**Dummy response (200 OK)**

Response also sets `Set-Cookie: mm_refresh=...; Path=/api/v1/identity/auth; HttpOnly; SameSite=Lax` and `Cache-Control: no-store`.

```json
{
  "status": true,
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJtaW51dGVtYXJ0LWlkZW50aXR5IiwiYXVkIjpbIm1pbnV0ZW1hcnQtYXBpIl0sInN1YiI6IjhhN2M1YjIyLTFmMmMtNDE0NC05ZDNiLTg5YzE3YmQyNGEwMSIsInJvbGVzIjpbIkNVU1RPTUVSIl19.signature",
    "tokenType": "Bearer",
    "expiresInSeconds": 600,
    "accountId": "8a7c5b22-1f2c-4144-9d3b-89c17bd24a01",
    "customerId": "3f9a1c44-6e2b-4a91-8c12-44d8f21e9b77",
    "firstName": "Aarav",
    "lastName": "Sharma",
    "dateOfBirth": "1998-05-14"
  },
  "message": "Registration completed successfully.",
  "errorCode": null
}
```

## Error Codes

| HTTP Status | `errorCode` | Meaning & Frontend Action |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Missing/invalid `firstName`, future `dateOfBirth`, or field length exceeded. Show inline form errors. |
| `401` | `INVALID_REGISTRATION_TOKEN` | Registration token expired (10 min TTL) or already consumed. Redirect user back to mobile OTP verification. |
| `403` | `ACCOUNT_UNAVAILABLE` | Account is blocked or deleted. |
