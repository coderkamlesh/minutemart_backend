# Phase 2 — Customer Delivery Address Plan

## 1. Status and scope

Status: proposed implementation plan, pending confirmation on open decisions before coding or applying migrations.

This document does not implement endpoints, change dependencies, modify configuration, or apply migrations.

### In scope

1. Customer delivery address persistence (`customer.customer_address`) via a new Flyway migration (`V5`).
2. CRUD endpoints for authenticated customers to create, list, fetch, update, delete, and switch their default delivery address.
3. Strict ownership enforcement (authenticated `accountId` -> `Customer` -> scoped `(addressId, customerId)` queries) and `ROLE_CUSTOMER` authorization.
4. Concurrency-safe default-address management and configurable per-customer address limits.
5. Public `customer::api` read contract (`CustomerAddressApi`, `CustomerAddressSnapshot`) for downstream modules such as `cart`, `order`, and `serviceability`.
6. Reusable JWT `accountId` extraction helper in `shared.security`.
7. Unit, WebMvc, and Spring Modulith verification tests, plus frontend API handoff and Bruno collection updates.

### Out of scope

- Dark-store serviceability checks or delivery-zone polygon validation during address CRUD (belongs to `serviceability` / `store` at browse, cart, and checkout time).
- Geocoding, reverse-geocoding, or third-party maps SDK integration.
- Customer profile updates, preferences (`CustomerPreference`), and wishlists (`WishlistItem`).
- Admin or support back-office address management endpoints.
- Speculative domain events for address mutations (no current downstream consumer).
- New business modules or external dependencies.

## 2. Existing project baseline

Observed in project source:

| Area | Current state |
|---|---|
| Java | 21 |
| Spring Boot | 4.0.8 |
| Spring Modulith | 2.0.8 |
| Customer persistence | `customer.customer` (`Customer`, `CustomerStatus`, `CustomerRepository`) |
| Latest migration | `V4__add_otp_challenge_request_ip.sql` (`customer` schema introduced in `V3__create_customer_schema.sql`) |
| Customer module boundary | Closed module with `allowedDependencies = {"identity :: api", "identity :: events"}` |
| Auth & JWT | Stateless OAuth2 Resource Server (`SecurityConfig`, `JwtAuthenticationConverter` mapping `roles` claim to `ROLE_<NAME>`) |
| Authenticated subject helper | `AccessTokenSubject` is package-private inside `identity.internal.web` (not accessible to `customer`) |
| Shared security package | `com.minutemart.quickcommerce.shared.security` exists (currently `.gitkeep`) |
| Order address design | `order/internal/schema` snapshots address fields onto `OrderAddress` at checkout |

Preserve all existing migrations (`V1`–`V4`); introduce `customer.customer_address` in `V5__create_customer_address_table.sql`.

## 3. Data model and Flyway migration

### 3.1 Proposed table (`V5__create_customer_address_table.sql`)

Aligns with `customer/internal/schema.txt` and `V3__create_customer_schema.sql` timestamp and naming conventions (`pk_`, `fk_`, `uq_`, `chk_`, `idx_`):

| Column | PostgreSQL type | Nullability / default | Notes |
|---|---|---|---|
| `id` | `UUID` | `NOT NULL` | Primary key (`pk_customer_address`) |
| `customer_id` | `UUID` | `NOT NULL` | Intra-module FK `fk_customer_address_customer` -> `customer.customer(id) ON DELETE CASCADE` |
| `label` | `VARCHAR(32)` or `VARCHAR(50)` | `NOT NULL` | Pending open decision #1 (enum vs free-text label) |
| `recipient_name` | `VARCHAR(100)` | `NOT NULL` | Delivery contact name |
| `recipient_phone` | `VARCHAR(16)` | `NOT NULL` | Delivery contact mobile number (10-digit Indian mobile format matching `OtpRequestPayload`) |
| `address_line_1` | `VARCHAR(255)` | `NOT NULL` | Flat / house number, floor, building |
| `address_line_2` | `VARCHAR(255)` | `NULL` | Area, street, sector |
| `landmark` | `VARCHAR(255)` | `NULL` | Nearby landmark |
| `city` | `VARCHAR(100)` | `NOT NULL` | City name |
| `state` | `VARCHAR(100)` | `NOT NULL` | State / region |
| `postal_code` | `VARCHAR(12)` | `NOT NULL` | Postal / PIN code (6-digit Indian PIN when `country_code = 'IN'`) |
| `country_code` | `CHAR(2)` | `NOT NULL DEFAULT 'IN'` | ISO 3166-1 alpha-2 uppercase country code |
| `latitude` | `NUMERIC(9, 6)` | `NOT NULL` (recommended) | `BigDecimal` in Java; `CHECK (latitude BETWEEN -90 AND 90)`; pending open decision #2 |
| `longitude` | `NUMERIC(9, 6)` | `NOT NULL` (recommended) | `BigDecimal` in Java; `CHECK (longitude BETWEEN -180 AND 180)`; pending open decision #2 |
| `delivery_instructions` | `VARCHAR(500)` | `NULL` | Gate code, leave-at-door note, etc. |
| `is_default` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | At most one `TRUE` per `customer_id` |
| `created_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | Creation timestamp (`Instant`) |
| `updated_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | Last update timestamp (`Instant`) |

### 3.2 Constraints and indexes

- `CONSTRAINT pk_customer_address PRIMARY KEY (id)`
- `CONSTRAINT fk_customer_address_customer FOREIGN KEY (customer_id) REFERENCES customer.customer (id) ON DELETE CASCADE`
- `CONSTRAINT chk_customer_address_latitude CHECK (latitude IS NULL OR (latitude >= -90 AND latitude <= 90))` (or non-null bounds if mandatory)
- `CONSTRAINT chk_customer_address_longitude CHECK (longitude IS NULL OR (longitude >= -180 AND longitude <= 180))` (or non-null bounds if mandatory)
- `CONSTRAINT chk_customer_address_country_code CHECK (country_code ~ '^[A-Z]{2}$')`
- Partial unique index enforcing the single-default invariant at the database level:
  ```sql
  CREATE UNIQUE INDEX uq_customer_address_default_per_customer
      ON customer.customer_address (customer_id)
      WHERE is_default = TRUE;
  ```
- Customer lookup index:
  ```sql
  CREATE INDEX idx_customer_address_customer_id
      ON customer.customer_address (customer_id);
  ```

### 3.3 Hard delete vs soft delete

Use **hard delete**. Because `order` snapshots delivery details into `OrderAddress` when an order is placed (and cross-module FKs are prohibited), deleting a saved `CustomerAddress` cannot break historical or in-flight orders, and avoids soft-delete filter leaks in count and default-uniqueness queries.

## 4. Business rules, invariants, and concurrency

### 4.1 Ownership and eligibility

- Resolve the caller's `accountId` exclusively from the validated JWT `sub` claim; never accept `customerId` or `accountId` from the request payload or path.
- Load `Customer` by `accountId`:
  - Missing customer -> `404` (`CUSTOMER_NOT_FOUND`).
  - `customer.getStatus() != CustomerStatus.ACTIVE` -> `403` (`CUSTOMER_INACTIVE`).
- Every single-address read, update, set-default, and delete query filters by **both** `id = :addressId` and `customer_id = :customerId` (`404 ADDRESS_NOT_FOUND` when absent or owned by another customer) to prevent IDOR.

### 4.2 Parent-row locking for write concurrency

All address mutations (`create`, `update`, `setDefault`, `delete`) run inside a customer-local `@Transactional` method and acquire a `PESSIMISTIC_WRITE` lock on the owning `customer.customer` row via `CustomerRepository.findByAccountIdForUpdate(accountId)`.

This serializes concurrent address writes for the **same** customer without blocking other customers, preventing:
- Race conditions bypassing the maximum address cap.
- Partial unique index violations on `uq_customer_address_default_per_customer` during concurrent creates or default switches.
- Lost default promotions when deleting and switching defaults concurrently.

### 4.3 Default-address lifecycle

1. **First address:** When a customer has 0 saved addresses, the newly created address is automatically marked `isDefault = true`, regardless of the request's `isDefault` flag.
2. **Create with `isDefault = true`:** Unset the current default address and flush before inserting the new default row so the partial unique index is never violated mid-transaction.
3. **Update:** Updates address details. If the request explicitly sets `isDefault = true` on a non-default address, unset and flush the current default first. Rejecting or disallowing unsetting the active default via update prevents leaving a customer with addresses and no default.
4. **Dedicated switch (`PATCH /{addressId}/default`):** Idempotent if already default; otherwise unsets and flushes the existing default, then marks the target address as default.
5. **Delete default:** When deleting the current default address and at least one other address remains, promote the most recently updated remaining address (`updatedAt DESC`) to `isDefault = true` within the same transaction.

### 4.4 Per-customer address limit

- Enforce a configurable maximum count per customer via `@ConfigurationProperties("customer.address")` (`maxPerCustomer`, default `15`).
- Reject creation beyond the limit with `409 Conflict` or `400 Bad Request` (`ADDRESS_LIMIT_EXCEEDED`).

## 5. Authentication, authorization, and module boundaries

### 5.1 Shared authenticated subject helper

- Add `com.minutemart.quickcommerce.shared.security.AuthenticatedAccount` to parse `UUID accountId` from `@AuthenticationPrincipal Jwt`.
- Keep it minimal and business-neutral (throws `BusinessException(HttpStatus.UNAUTHORIZED, CommonErrorCode.UNAUTHORIZED)` if the token or subject UUID is missing/invalid).
- `customer` and future modules (`cart`, `order`, `delivery`) reuse this without violating `identity`'s closed internal boundary.

### 5.2 Endpoint authorization

- Update `SecurityConfig` so `/api/v1/customer/registration/complete` remains `permitAll()` (uses the single-use registration credential), while all other `/api/v1/customer/**` routes require `hasRole("CUSTOMER")`.

### 5.3 Cross-module API contract (`customer::api`)

Expose immutable read-only contracts in `com.minutemart.quickcommerce.customer.api` (never JPA entities or repositories):

- `CustomerAddressApi`
  - `Optional<CustomerAddressSnapshot> findAddress(UUID customerId, UUID addressId)`
  - `Optional<CustomerAddressSnapshot> findDefaultAddress(UUID customerId)`
- `CustomerAddressSnapshot` (immutable `record` with `@Builder`)
  - Fields: `id`, `customerId`, `label`, `recipientName`, `recipientPhone`, `addressLine1`, `addressLine2`, `landmark`, `city`, `state`, `postalCode`, `countryCode`, `latitude`, `longitude`, `deliveryInstructions`, `isDefault`.

### 5.4 Boundary preservation

- `customer` keeps `allowedDependencies = {"identity :: api", "identity :: events"}` — no dependency added on `serviceability`, `store`, or `order`.
- `customer/events` remains unchanged until an actual downstream consumer requires address lifecycle events.

## 6. Proposed HTTP surface

Base path: `/api/v1/customer/addresses`. All responses use the standard `ApiResponse<T>` envelope and `Cache-Control: no-store`.

| Method | Route | Auth | Purpose | Success |
|---|---|---|---|---|
| `POST` | `/api/v1/customer/addresses` | Bearer (`ROLE_CUSTOMER`) | Create a delivery address | `201 Created` |
| `GET` | `/api/v1/customer/addresses` | Bearer (`ROLE_CUSTOMER`) | List customer's addresses (`isDefault DESC, updatedAt DESC`) | `200 OK` |
| `GET` | `/api/v1/customer/addresses/{addressId}` | Bearer (`ROLE_CUSTOMER`) | Fetch a single address owned by the customer | `200 OK` |
| `PUT` | `/api/v1/customer/addresses/{addressId}` | Bearer (`ROLE_CUSTOMER`) | Update an existing address | `200 OK` |
| `PATCH` | `/api/v1/customer/addresses/{addressId}/default` | Bearer (`ROLE_CUSTOMER`) | Set the specified address as default | `200 OK` |
| `DELETE` | `/api/v1/customer/addresses/{addressId}` | Bearer (`ROLE_CUSTOMER`) | Delete an address (auto-promotes next default if needed) | `200 OK` |

### Validation rules

- `recipientName`: `@NotBlank`, max 100 chars, trimmed.
- `recipientPhone`: `@NotBlank`, matches `^[6-9]\d{9}$`.
- `addressLine1`: `@NotBlank`, max 255 chars, trimmed.
- `addressLine2`, `landmark`: optional, max 255 chars, trimmed to `null` if blank.
- `city`, `state`: `@NotBlank`, max 100 chars, trimmed.
- `postalCode`: `@NotBlank`, matches `^[1-9]\d{5}$` (for `IN`), max 12 chars.
- `countryCode`: optional in request (defaults to `"IN"`), uppercase ISO alpha-2 (`^[A-Z]{2}$`).
- `latitude`: `@DecimalMin("-90.0")`, `@DecimalMax("90.0")` (plus `@NotNull` if mandatory).
- `longitude`: `@DecimalMin("-180.0")`, `@DecimalMax("180.0")` (plus `@NotNull` if mandatory).
- `deliveryInstructions`: optional, max 500 chars, trimmed to `null` if blank.

### Module error codes (`CustomerErrorCode`)

| HTTP status | Error code | Meaning |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Invalid request fields (handled by `GlobalExceptionHandler`) |
| `400` | `CANNOT_UNSET_DEFAULT_ADDRESS` | Attempted to unset the active default address directly without choosing another default |
| `401` | `UNAUTHORIZED` | Missing/invalid JWT access token |
| `403` | `FORBIDDEN` | Authenticated account lacks `ROLE_CUSTOMER` |
| `403` | `CUSTOMER_INACTIVE` | Customer profile is `INACTIVE` or `SUSPENDED` |
| `404` | `CUSTOMER_NOT_FOUND` | No customer profile exists for the authenticated account |
| `404` | `ADDRESS_NOT_FOUND` | Address ID does not exist or does not belong to the authenticated customer |
| `409` | `ADDRESS_LIMIT_EXCEEDED` | Customer has reached the configured `maxPerCustomer` address limit |

## 7. Internal package structure

```text
shared/
└── security/
    └── AuthenticatedAccount.java

customer/
├── api/
│   ├── CustomerAddressApi.java
│   └── CustomerAddressSnapshot.java
└── internal/
    ├── config/
    │   ├── CustomerAddressConfig.java
    │   └── CustomerAddressProperties.java
    ├── dto/
    │   ├── CreateAddressRequest.java
    │   ├── CustomerAddressResponse.java
    │   └── UpdateAddressRequest.java
    ├── entity/
    │   └── CustomerAddress.java
    ├── enums/
    │   ├── AddressLabel.java          # if enum option is approved
    │   └── CustomerErrorCode.java
    ├── exception/
    │   └── CustomerException.java
    ├── repository/
    │   ├── CustomerAddressRepository.java
    │   └── CustomerRepository.java    # add findByAccountIdForUpdate
    ├── service/
    │   └── CustomerAddressService.java
    └── web/
        └── CustomerAddressController.java
```

Design notes:
- Keep `CustomerAddress` invariants and normalization in its constructor and domain methods (`updateDetails`, `markAsDefault`, `unmarkDefault`); do not place class-level `@Builder` on JPA entities.
- Use `@Builder` on records with 5+ fields (`CreateAddressRequest`, `UpdateAddressRequest`, `CustomerAddressResponse`, `CustomerAddressSnapshot`).
- Use package-private visibility for `CustomerAddressController` with `@RequiredArgsConstructor(access = AccessLevel.PACKAGE)`.

## 8. Configuration and dependency gate

- **Dependencies:** No new Maven dependencies are required. Existing `pom.xml` already provides Spring Data JPA, Spring Validation, Spring Security OAuth2 Resource Server, Flyway, PostgreSQL, Spring Modulith, and Lombok.
- **Configuration (`application.yaml`):**
  ```yaml
  customer:
    address:
      max-per-customer: 15
  ```
- Bind through `@ConfigurationProperties(prefix = "customer.address")` with `@Validated` and `@Min(1) @Max(50)` so invalid configuration fails fast at startup.

## 9. Open decisions requiring confirmation

1. **`label` representation:**
   - Option A (recommended for consistent UI chips): `AddressLabel` enum (`HOME`, `WORK`, `OTHER`) + optional `custom_label VARCHAR(50)` when `label = OTHER`.
   - Option B (strictly matches current `schema.txt`): trimmed `VARCHAR(50)` free-text `label` (e.g., `"Home"`, `"Office"`, `"Mom's Place"`).
2. **`latitude` and `longitude` nullability:**
   - Recommended: `NOT NULL` (mandatory on create and update) because quick-commerce dark-store matching and delivery routing depend on coordinates.

## 10. Implementation sequence and planned verification matrix

### Sequence

1. Finalize open decisions (#1 and #2).
2. Add `V5__create_customer_address_table.sql` and `customer.address` config in `application.yaml`.
3. Add `shared/security/AuthenticatedAccount.java` and update `SecurityConfig` for `/api/v1/customer/**` `ROLE_CUSTOMER` enforcement.
4. Implement `customer/api/` contracts (`CustomerAddressApi`, `CustomerAddressSnapshot`) and `customer/internal/` domain, repository, config properties, error codes, service, DTOs, and controller.
5. Add unit and WebMvc tests, and update frontend API handoff (`docs/api-handoff/customer-apis.md`) and Bruno collection (`docs/bruno/customer/`).

### Planned verification matrix

- **Domain & service invariants (`CustomerAddressServiceTest`):**
  - First address created for a customer is automatically set as default.
  - Creating a new address with `isDefault = true` unsets the previous default before saving.
  - Switching default via `setDefault` is idempotent on the current default and flips cleanly on another address.
  - Attempting to unset the current default on update fails with `CANNOT_UNSET_DEFAULT_ADDRESS`.
  - Deleting the default address promotes the most recently updated remaining address; deleting the last address succeeds with no remaining default.
  - Creating an address beyond `maxPerCustomer` fails with `ADDRESS_LIMIT_EXCEEDED`.
  - Inactive/suspended customer is rejected with `CUSTOMER_INACTIVE`.
  - Accessing/modifying/deleting another customer's `addressId` returns `ADDRESS_NOT_FOUND`.
- **Web layer (`CustomerAddressControllerTest`):**
  - Unauthenticated requests return `401`; non-`CUSTOMER` roles return `403`.
  - Invalid phone, postal code, coordinates, or blank required fields return `400 VALIDATION_ERROR`.
  - Proper HTTP status codes (`201` create, `200` list/get/update/default/delete, `404` missing, `409` limit exceeded) and `ApiResponse` envelope.
- **Module boundaries:**
  - `ApplicationModules.of(QuickcommerceApplication.class).verify()` passes with no cyclic or internal-package violations.

## 11. Completion criteria

Phase 2 customer delivery addresses is complete when:

- `V5__create_customer_address_table.sql` cleanly validates with `spring.jpa.hibernate.ddl-auto: validate` and enforces the single-default partial unique index.
- All 6 REST endpoints work end-to-end under `ROLE_CUSTOMER` with ownership isolation.
- Concurrency-safe default switching, auto-default on first address, auto-promotion on default deletion, and configurable address limits are implemented and tested.
- `customer::api` exposes `CustomerAddressApi` and `CustomerAddressSnapshot` without leaking JPA entities.
- Spring Modulith verification passes and API handoff + Bruno requests are updated.
