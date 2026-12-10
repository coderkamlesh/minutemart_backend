# Customer — Frontend API Handoff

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

---

### 2. Add Delivery Address

`POST /api/v1/customer/addresses` — Add a new delivery address for the authenticated customer. The first saved address is automatically marked as default. (Auth: Bearer Token, Role: `CUSTOMER`)

**Dummy request**

- **Example URL:** `POST /api/v1/customer/addresses`
- **Headers:**

  ```http
  Accept: application/json
  Authorization: Bearer <accessToken>
  Content-Type: application/json
  ```

- **Request body:**

  ```json
  {
    "label": "HOME",
    "customLabel": null,
    "recipientName": "Aarav Sharma",
    "recipientPhone": "9876543210",
    "addressLine1": "Flat 402, Green Heights",
    "addressLine2": "Sector 62",
    "landmark": "Near Metro Station",
    "city": "Noida",
    "state": "Uttar Pradesh",
    "postalCode": "201309",
    "countryCode": "IN",
    "latitude": 28.627981,
    "longitude": 77.364857,
    "deliveryInstructions": "Ring doorbell twice",
    "isDefault": true
  }
  ```

  - `label` (string, required): One of `HOME`, `WORK`, `OTHER`.
  - `customLabel` (string, optional, max 50 chars): Stored only when `label` is `OTHER`; ignored otherwise.
  - `recipientName` (string, required, max 100 chars): Recipient full name.
  - `recipientPhone` (string, required): 10-digit Indian mobile number (`^[6-9]\d{9}$`).
  - `addressLine1` (string, required, max 255 chars): Flat / house number, floor, building.
  - `addressLine2` (string, optional, max 255 chars): Area, street, sector.
  - `landmark` (string, optional, max 255 chars): Nearby landmark.
  - `city` (string, required, max 100 chars): City name.
  - `state` (string, required, max 100 chars): State or region.
  - `postalCode` (string, required): 6-digit Indian PIN code (`^[1-9]\d{5}$`).
  - `countryCode` (string, optional, default `"IN"`): 2-letter ISO alpha-2 code (e.g., `"IN"`).
  - `latitude` (number, required): Latitude between `-90.0` and `90.0`.
  - `longitude` (number, required): Longitude between `-180.0` and `180.0`.
  - `deliveryInstructions` (string, optional, max 500 chars): Gate code or drop-off note.
  - `isDefault` (boolean, optional): Marks this address as default if `true` (always `true` for the first address).

**Dummy response (201 Created)**

```json
{
  "status": true,
  "data": {
    "id": "9b41d0f2-7d3e-4b65-a1c8-2f5a98b7c123",
    "label": "HOME",
    "customLabel": null,
    "recipientName": "Aarav Sharma",
    "recipientPhone": "9876543210",
    "addressLine1": "Flat 402, Green Heights",
    "addressLine2": "Sector 62",
    "landmark": "Near Metro Station",
    "city": "Noida",
    "state": "Uttar Pradesh",
    "postalCode": "201309",
    "countryCode": "IN",
    "latitude": 28.627981,
    "longitude": 77.364857,
    "deliveryInstructions": "Ring doorbell twice",
    "isDefault": true,
    "createdAt": "2026-12-10T11:50:00Z",
    "updatedAt": "2026-12-10T11:50:00Z"
  },
  "message": "Delivery address added successfully.",
  "errorCode": null
}
```

---

### 3. List Delivery Addresses

`GET /api/v1/customer/addresses` — List all saved delivery addresses for the authenticated customer, ordered with the default address first followed by most recently updated. (Auth: Bearer Token, Role: `CUSTOMER`)

**Dummy request**

- **Example URL:** `GET /api/v1/customer/addresses`
- **Headers:**

  ```http
  Accept: application/json
  Authorization: Bearer <accessToken>
  ```

**Dummy response (200 OK)**

```json
{
  "status": true,
  "data": [
    {
      "id": "9b41d0f2-7d3e-4b65-a1c8-2f5a98b7c123",
      "label": "HOME",
      "customLabel": null,
      "recipientName": "Aarav Sharma",
      "recipientPhone": "9876543210",
      "addressLine1": "Flat 402, Green Heights",
      "addressLine2": "Sector 62",
      "landmark": "Near Metro Station",
      "city": "Noida",
      "state": "Uttar Pradesh",
      "postalCode": "201309",
      "countryCode": "IN",
      "latitude": 28.627981,
      "longitude": 77.364857,
      "deliveryInstructions": "Ring doorbell twice",
      "isDefault": true,
      "createdAt": "2026-12-10T11:50:00Z",
      "updatedAt": "2026-12-10T11:50:00Z"
    }
  ],
  "message": "Delivery addresses fetched successfully.",
  "errorCode": null
}
```

---

### 4. Get Delivery Address

`GET /api/v1/customer/addresses/{addressId}` — Fetch a single delivery address owned by the authenticated customer. (Auth: Bearer Token, Role: `CUSTOMER`)

**Dummy request**

- **Example URL:** `GET /api/v1/customer/addresses/9b41d0f2-7d3e-4b65-a1c8-2f5a98b7c123`
- **Path variables:**
  - `addressId` (UUID): Delivery address identifier (e.g. `9b41d0f2-7d3e-4b65-a1c8-2f5a98b7c123`)
- **Headers:**

  ```http
  Accept: application/json
  Authorization: Bearer <accessToken>
  ```

**Dummy response (200 OK)**

```json
{
  "status": true,
  "data": {
    "id": "9b41d0f2-7d3e-4b65-a1c8-2f5a98b7c123",
    "label": "HOME",
    "customLabel": null,
    "recipientName": "Aarav Sharma",
    "recipientPhone": "9876543210",
    "addressLine1": "Flat 402, Green Heights",
    "addressLine2": "Sector 62",
    "landmark": "Near Metro Station",
    "city": "Noida",
    "state": "Uttar Pradesh",
    "postalCode": "201309",
    "countryCode": "IN",
    "latitude": 28.627981,
    "longitude": 77.364857,
    "deliveryInstructions": "Ring doorbell twice",
    "isDefault": true,
    "createdAt": "2026-12-10T11:50:00Z",
    "updatedAt": "2026-12-10T11:50:00Z"
  },
  "message": "Delivery address fetched successfully.",
  "errorCode": null
}
```

---

### 5. Update Delivery Address

`PUT /api/v1/customer/addresses/{addressId}` — Update an existing delivery address. Passing `isDefault: true` promotes it to default; passing `isDefault: false` on the currently active default address is rejected. (Auth: Bearer Token, Role: `CUSTOMER`)

**Dummy request**

- **Example URL:** `PUT /api/v1/customer/addresses/9b41d0f2-7d3e-4b65-a1c8-2f5a98b7c123`
- **Path variables:**
  - `addressId` (UUID): Delivery address identifier (e.g. `9b41d0f2-7d3e-4b65-a1c8-2f5a98b7c123`)
- **Headers:**

  ```http
  Accept: application/json
  Authorization: Bearer <accessToken>
  Content-Type: application/json
  ```

- **Request body:**

  ```json
  {
    "label": "WORK",
    "customLabel": null,
    "recipientName": "Aarav Sharma",
    "recipientPhone": "9876543210",
    "addressLine1": "Tower B, 7th Floor",
    "addressLine2": "DLF Cyber Hub",
    "landmark": "Opposite Main Gate",
    "city": "Gurugram",
    "state": "Haryana",
    "postalCode": "122002",
    "countryCode": "IN",
    "latitude": 28.494976,
    "longitude": 77.089542,
    "deliveryInstructions": "Leave at reception",
    "isDefault": true
  }
  ```

**Dummy response (200 OK)**

```json
{
  "status": true,
  "data": {
    "id": "9b41d0f2-7d3e-4b65-a1c8-2f5a98b7c123",
    "label": "WORK",
    "customLabel": null,
    "recipientName": "Aarav Sharma",
    "recipientPhone": "9876543210",
    "addressLine1": "Tower B, 7th Floor",
    "addressLine2": "DLF Cyber Hub",
    "landmark": "Opposite Main Gate",
    "city": "Gurugram",
    "state": "Haryana",
    "postalCode": "122002",
    "countryCode": "IN",
    "latitude": 28.494976,
    "longitude": 77.089542,
    "deliveryInstructions": "Leave at reception",
    "isDefault": true,
    "createdAt": "2026-12-10T11:50:00Z",
    "updatedAt": "2026-12-10T11:55:00Z"
  },
  "message": "Delivery address updated successfully.",
  "errorCode": null
}
```

---

### 6. Set Default Delivery Address

`PATCH /api/v1/customer/addresses/{addressId}/default` — Mark the specified delivery address as the customer's default address (idempotent if already default). (Auth: Bearer Token, Role: `CUSTOMER`)

**Dummy request**

- **Example URL:** `PATCH /api/v1/customer/addresses/9b41d0f2-7d3e-4b65-a1c8-2f5a98b7c123/default`
- **Path variables:**
  - `addressId` (UUID): Delivery address identifier (e.g. `9b41d0f2-7d3e-4b65-a1c8-2f5a98b7c123`)
- **Headers:**

  ```http
  Accept: application/json
  Authorization: Bearer <accessToken>
  ```

**Dummy response (200 OK)**

```json
{
  "status": true,
  "data": {
    "id": "9b41d0f2-7d3e-4b65-a1c8-2f5a98b7c123",
    "label": "WORK",
    "customLabel": null,
    "recipientName": "Aarav Sharma",
    "recipientPhone": "9876543210",
    "addressLine1": "Tower B, 7th Floor",
    "addressLine2": "DLF Cyber Hub",
    "landmark": "Opposite Main Gate",
    "city": "Gurugram",
    "state": "Haryana",
    "postalCode": "122002",
    "countryCode": "IN",
    "latitude": 28.494976,
    "longitude": 77.089542,
    "deliveryInstructions": "Leave at reception",
    "isDefault": true,
    "createdAt": "2026-12-10T11:50:00Z",
    "updatedAt": "2026-12-10T11:56:00Z"
  },
  "message": "Default delivery address updated successfully.",
  "errorCode": null
}
```

---

### 7. Delete Delivery Address

`DELETE /api/v1/customer/addresses/{addressId}` — Permanently delete a saved delivery address. If the deleted address was the default and other addresses exist, the most recently updated remaining address is automatically promoted to default. (Auth: Bearer Token, Role: `CUSTOMER`)

**Dummy request**

- **Example URL:** `DELETE /api/v1/customer/addresses/9b41d0f2-7d3e-4b65-a1c8-2f5a98b7c123`
- **Path variables:**
  - `addressId` (UUID): Delivery address identifier (e.g. `9b41d0f2-7d3e-4b65-a1c8-2f5a98b7c123`)
- **Headers:**

  ```http
  Accept: application/json
  Authorization: Bearer <accessToken>
  ```

**Dummy response (200 OK)**

```json
{
  "status": true,
  "data": null,
  "message": "Delivery address deleted successfully.",
  "errorCode": null
}
```

---

### 8. Get Customer Profile

`GET /api/v1/customer/profile` — Fetch the authenticated customer's profile details. (Auth: Bearer Token, Role: `CUSTOMER`)

**Dummy request**

- **Example URL:** `GET /api/v1/customer/profile`
- **Headers:**

  ```http
  Accept: application/json
  Authorization: Bearer <accessToken>
  ```

**Dummy response (200 OK)**

```json
{
  "status": true,
  "data": {
    "customerId": "3f9a1c44-6e2b-4a91-8c12-44d8f21e9b77",
    "accountId": "8a7c5b22-1f2c-4144-9d3b-89c17bd24a01",
    "firstName": "Aarav",
    "lastName": "Sharma",
    "profileImageUrl": "https://cdn.minutemart.in/avatars/aarav.png",
    "dateOfBirth": "1998-05-14",
    "status": "ACTIVE",
    "createdAt": "2026-12-10T10:00:00Z",
    "updatedAt": "2026-12-10T11:30:00Z"
  },
  "message": "Customer profile fetched successfully.",
  "errorCode": null
}
```

---

### 9. Update Customer Profile

`PUT /api/v1/customer/profile` — Update the authenticated customer's profile details. (Auth: Bearer Token, Role: `CUSTOMER`)

**Dummy request**

- **Example URL:** `PUT /api/v1/customer/profile`
- **Headers:**

  ```http
  Accept: application/json
  Authorization: Bearer <accessToken>
  Content-Type: application/json
  ```

- **Request body:**

  ```json
  {
    "firstName": "Aarav",
    "lastName": "Sharma",
    "dateOfBirth": "1998-05-14",
    "profileImageUrl": "https://cdn.minutemart.in/avatars/aarav.png"
  }
  ```

  - `firstName` (string, required, max 100 chars): Customer first name.
  - `lastName` (string, optional, max 100 chars): Customer last name.
  - `dateOfBirth` (string, required, `YYYY-MM-DD`, past or present): Calendar date of birth.
  - `profileImageUrl` (string, optional, max 512 chars): Valid `http://` or `https://` image URL.

**Dummy response (200 OK)**

```json
{
  "status": true,
  "data": {
    "customerId": "3f9a1c44-6e2b-4a91-8c12-44d8f21e9b77",
    "accountId": "8a7c5b22-1f2c-4144-9d3b-89c17bd24a01",
    "firstName": "Aarav",
    "lastName": "Sharma",
    "profileImageUrl": "https://cdn.minutemart.in/avatars/aarav.png",
    "dateOfBirth": "1998-05-14",
    "status": "ACTIVE",
    "createdAt": "2026-12-10T10:00:00Z",
    "updatedAt": "2026-12-10T12:00:00Z"
  },
  "message": "Customer profile updated successfully.",
  "errorCode": null
}
```

---

### 10. Get Customer Preferences

`GET /api/v1/customer/preferences` — Fetch the authenticated customer's language, marketing, and dietary preferences. Returns default values if not yet configured. (Auth: Bearer Token, Role: `CUSTOMER`)

**Dummy request**

- **Example URL:** `GET /api/v1/customer/preferences`
- **Headers:**

  ```http
  Accept: application/json
  Authorization: Bearer <accessToken>
  ```

**Dummy response (200 OK)**

```json
{
  "status": true,
  "data": {
    "preferredLanguage": "en",
    "marketingOptIn": false,
    "dietaryPreferences": ["VEG", "JAIN"],
    "updatedAt": "2026-12-10T12:05:00Z"
  },
  "message": "Customer preferences fetched successfully.",
  "errorCode": null
}
```

---

### 11. Update Customer Preferences

`PUT /api/v1/customer/preferences` — Create or update the authenticated customer's preferences. (Auth: Bearer Token, Role: `CUSTOMER`)

**Dummy request**

- **Example URL:** `PUT /api/v1/customer/preferences`
- **Headers:**

  ```http
  Accept: application/json
  Authorization: Bearer <accessToken>
  Content-Type: application/json
  ```

- **Request body:**

  ```json
  {
    "preferredLanguage": "hi",
    "marketingOptIn": true,
    "dietaryPreferences": ["VEG", "JAIN"]
  }
  ```

  - `preferredLanguage` (string, required): Language code matching `^[a-z]{2}(-[A-Z]{2})?$` (e.g., `"en"`, `"hi"`, `"en-IN"`).
  - `marketingOptIn` (boolean, required): Whether the customer opts in to marketing communications.
  - `dietaryPreferences` (array of strings, required): Zero or more of `VEG`, `NON_VEG`, `EGGETARIAN`, `VEGAN`, `JAIN`, `GLUTEN_FREE`, `DAIRY_FREE`. Duplicates are deduplicated automatically.

**Dummy response (200 OK)**

```json
{
  "status": true,
  "data": {
    "preferredLanguage": "hi",
    "marketingOptIn": true,
    "dietaryPreferences": ["VEG", "JAIN"],
    "updatedAt": "2026-12-10T12:05:00Z"
  },
  "message": "Customer preferences updated successfully.",
  "errorCode": null
}
```

---

## Error Codes

| HTTP Status | `errorCode` | Meaning & Frontend Action |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Missing or invalid request fields. Show inline form errors. |
| `400` | `CANNOT_UNSET_DEFAULT_ADDRESS` | Attempted to unset the active default address directly. Prompt the user to choose another default address instead. |
| `401` | `UNAUTHORIZED` | Missing, expired, or invalid Bearer access token. Refresh session or redirect to login. |
| `401` | `INVALID_REGISTRATION_TOKEN` | Registration token expired (10 min TTL) or already consumed. Redirect user back to mobile OTP verification. |
| `403` | `FORBIDDEN` | Authenticated account does not have `CUSTOMER` role. |
| `403` | `ACCOUNT_UNAVAILABLE` | Account is blocked or deleted. |
| `403` | `CUSTOMER_INACTIVE` | Customer profile is inactive or suspended. |
| `404` | `CUSTOMER_NOT_FOUND` | No customer profile exists for the authenticated account. |
| `404` | `ADDRESS_NOT_FOUND` | Address does not exist or does not belong to the authenticated customer. |
| `409` | `ADDRESS_LIMIT_EXCEEDED` | Customer has reached the maximum saved delivery addresses limit (15). Ask user to delete an older address first. |
