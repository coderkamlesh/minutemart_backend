# Phase 1 — Identity Authentication Plan

## 1. Status and scope

Status: proposed implementation plan, not an approved API contract or database design.

Agreed direction:

- Implement access and refresh tokens in the existing identity module.
- Browser refresh tokens use an HttpOnly cookie.
- Protect cookie-authenticated operations against CSRF.
- Keep the existing modular monolith and module boundaries.

Confirmed consumer authentication flow:

- Accept only a mobile number for authentication; no password or email verification.
- Verify the mobile number with an OTP before deciding the next step.
- A registered consumer receives access/refresh tokens immediately after successful OTP verification.
- An unregistered consumer must submit name, date of birth, and the approved necessary profile details before receiving access/refresh tokens.
- OTP verification alone does not make an incomplete consumer registration a registered consumer.

This document does not implement endpoints, change dependencies, modify configuration, or apply migrations.

### In scope

1. Phone OTP request and verification.
2. Registration-state resolution after successful mobile OTP verification.
3. New-consumer registration with name, date of birth, and approved required profile details before token issuance.
4. Short-lived JWT access tokens.
5. Opaque refresh tokens, server-side session persistence, and rotation.
6. Refresh-token reuse detection and session revocation.
7. Browser cookie, CSRF, and CORS policies.
8. Logout and logout-all behavior.
9. Approved identity registration contracts/events for customer onboarding.

### Out of scope

- Customer profile management beyond the initial required registration details.
- Addresses, preferences, and wishlists.
- Password login, email verification, social login, and password recovery.
- Full authorization-server infrastructure or third-party OAuth integrations.
- Native mobile implementation; its refresh-token transport requires a separate contract.
- New business modules, brokers, distributed caches, or custom outbox infrastructure.

## 2. Existing project baseline

Observed in project source:

| Area | Current state |
|---|---|
| Java | 21 |
| Spring Boot | 4.0.8 |
| Spring Modulith | 2.0.8 |
| Identity persistence | Account, AccountRole, Session, OtpChallenge |
| Migration | `src/main/resources/db/migration/V1__create_identity_schema.sql` |
| Session lookup | Refresh-hash lookup with a pessimistic write lock |
| OTP lookup | Challenge lookup with a pessimistic write lock |
| Identity boundary | No business-module dependencies |
| Customer boundary | Declares a dependency on identity events |
| JWT dependencies | No explicit resource-server or JOSE dependency declarations in `pom.xml` |

The existing session stores only one refresh-token hash. Overwriting that hash during rotation would lose the information required to recognize an old token. Reuse detection therefore requires retained token history.

Preserve V1; any approved persistence extension must use a new globally unique migration version.

## 3. Target security model

### 3.1 Access token

- Signed JWT returned in the response body.
- Browser stores it in memory, not localStorage or sessionStorage.
- Browser sends it explicitly in `Authorization: Bearer <token>`.
- Proposed lifetime: 10 minutes.
- Proposed claims: `iss`, `aud`, `sub` containing account ID, `iat`, `exp`, `jti`, `sid`, and authorized roles.
- Exclude phone numbers, OTPs, refresh tokens, and unnecessary personal data.
- Validate signature, an explicit algorithm allowlist, issuer, audience, expiry, and required claims.
- Use managed signing material outside source control; select the signing algorithm and key-rotation policy before implementation.
- Do not implement custom JWT signing or parsing.

`sid` identifies the login session but does not itself make JWT revocation immediate. Under the proposed stateless resource-access model, an already-issued access token remains usable until expiry.

### 3.2 Refresh token

- Cryptographically random opaque token, not a JWT.
- Proposed entropy: at least 256 random bits.
- Raw value exists only during issuance and in the browser cookie.
- Store only a cryptographic hash in the database; never log the raw value.
- Rotate on every successful refresh.
- Proposed absolute session lifetime: 14 days from login.
- Rotation does not extend that absolute deadline.
- Each login creates an independent session/token family.
- Device ID and IP address are audit metadata, not proof of identity.

### 3.3 Registration-only credential

For an OTP-verified consumer who has not completed registration:

- Return a short-lived, opaque, single-use registration credential instead of access/refresh tokens.
- Proposed lifetime: 10 minutes; expiry requires mobile OTP verification again.
- Bind the credential to the verified mobile identity and registration purpose.
- Store only its hash; do not log the raw credential.
- Accept it only for completing the bound consumer registration, never as a business-API bearer token or refresh token.
- Keep it in browser memory and submit it explicitly with the registration-completion request.
- Derive the mobile identity from server-side verified state; never trust a replacement mobile/account ID supplied by the client.
- Restrict retries and concurrent completion; consume it only as part of a safely finalized registration.

This credential proves mobile verification for onboarding; it does not grant authenticated customer access.

### 3.4 Browser cookie

Proposed production policy:

| Attribute | Policy |
|---|---|
| Name | `mm_refresh` |
| HttpOnly | Enabled |
| Secure | Enabled; HTTPS required |
| SameSite | `Lax` for the intended same-site deployment |
| Domain | Omitted, producing a host-only cookie |
| Path | `/api/v1/identity/auth` |
| Max-Age | Remaining absolute session lifetime |

- The refresh value is not returned in a browser JSON response.
- Refresh and logout routes must fall within the cookie path.
- Cookie deletion uses the same name, path, and domain policy.
- Cookie path limits transmission; it is not an authorization boundary.
- Local development needs an explicit transport policy; production must reject insecure settings.
- Cross-origin is not necessarily cross-site: frontend and API subdomains can be same-site when their schemes and registrable domain match.
- Truly cross-site deployment requires a separate review of `SameSite=None; Secure`, CSRF, credentialed CORS, and third-party-cookie restrictions.

## 4. CSRF and CORS policy

### 4.1 Why CSRF protection remains necessary

HttpOnly prevents JavaScript from reading the refresh cookie. It does not stop the browser from automatically sending it. Access-token usage elsewhere does not protect a cookie-authenticated refresh or logout request.

### 4.2 Proposed CSRF design

Use a supported CSRF-token mechanism for browser authentication routes:

1. Browser obtains a CSRF token from a bootstrap endpoint.
2. Browser sends the token in an explicit request header on unsafe authentication requests.
3. Server validates the submitted token using the selected supported repository/handler.
4. Refresh-token cookies remain HttpOnly.
5. If a CSRF cookie is intentionally JavaScript-readable, it contains only CSRF material, never an authentication token.
6. Renew/bootstrap CSRF material after authentication or logout when the selected integration clears it.

The exact repository, request handler, header name, and bootstrap representation must be verified against the project's managed Spring Security version before coding. Do not copy newer documentation APIs without checking compatibility.

Route policy:

| Route type | Policy |
|---|---|
| CSRF bootstrap GET | Public, safe, no authentication changes |
| OTP request/verify POST | CSRF-protected browser auth flow; public access does not mean CSRF bypass |
| Refresh POST | CSRF protection required |
| Cookie-based logout POST | CSRF protection required |
| Logout-all POST | Bearer authentication required; include in protected auth-route policy |
| Business API using only explicit bearer authentication | May be excluded from CSRF checks |

Only exclude an API if it cannot authenticate through ambient cookies, HTTP Basic, or fallback sessions.

SameSite is defense in depth, not the only CSRF control. CORS alone is not a complete CSRF defense.

### 4.3 CORS

- Allow only approved frontend origins; never reflect arbitrary origins.
- Enable credentials only where needed for browser cookie flows.
- Allow the selected CSRF header and Authorization header explicitly.
- Handle preflight without requiring user authentication.
- Do not combine wildcard allowed origins with credentialed browser requests.
- Validate untrusted request origins as additional defense where appropriate.

## 5. Proposed HTTP surface

All routes below are proposals requiring contract approval.

Base path: `/api/v1/identity/auth`.

| Method | Route | Purpose | Success |
|---|---|---|---|
| GET | `/csrf` | Bootstrap current CSRF material | 200 |
| POST | `/otp/request` | Request a phone OTP | 202 |
| POST | `/otp/verify` | Consume OTP; return tokens or registration-required result | 200 |
| POST | `/refresh` | Rotate refresh token and issue access token | 200 |
| POST | `/logout` | Revoke current cookie session and clear cookie | 204 |
| POST | `/logout-all` | Revoke all sessions owned by the bearer-authenticated account | 204 |

`/otp/verify` consumes the OTP and resolves registration state. Issue tokens only for a fully registered consumer.

Proposed additional customer-owned route:

| Method | Route | Purpose | Success |
|---|---|---|---|
| POST | `/api/v1/customer/registration/complete` | Complete profile using a registration-only credential, then issue tokens | 200 |

This route is outside the refresh-cookie path deliberately: registration uses its explicit limited credential, not a refresh cookie. Its exact browser CSRF policy must be finalized with the selected security integration; include it in the protected browser onboarding flow by default.

### 5.1 OTP request

Proposed input: normalized mobile number only, with a fixed consumer-authentication purpose controlled by the server.

Proposed output: challenge ID, expiry, and retry-after information. Never return the OTP.

- Apply per-destination and per-source throttling.
- Avoid responses that reveal whether the account already exists.
- Define normalization and supported country policy before coding.
- Use a provider-independent internal delivery seam; approve any new external dependency separately.
- Never log OTP values, including in production diagnostics.
- Do not hold a database transaction open during an SMS provider call.
- Define provider-failure and resend behavior so failed delivery does not produce a misleading success.

### 5.2 OTP verification

Proposed input: challenge ID, OTP code, and optional device metadata.

Proposed output is a discriminated response:

| Result | Response | Refresh cookie |
|---|---|---|
| `AUTHENTICATED` | Access token, `Bearer` token type, access expiry, minimal account identification | Issued |
| `REGISTRATION_REQUIRED` | Registration-only credential, its expiry, approved required-field metadata if needed | Not issued |

Do not expose registration state before successful OTP verification. Resolve registration from a durable completed-registration marker, not merely the existence of an identity account or a CUSTOMER role.

- Lock the challenge before inspecting or updating attempts/consumption.
- Reject expired, consumed, wrong-purpose, or exhausted challenges.
- Bind successful login to the destination stored in the challenge, not an arbitrary replacement phone from the request.
- Use a suitable one-way verifier for low-entropy OTPs; do not use an unkeyed fast hash alone.
- Proposed OTP lifetime: 5 minutes; proposed maximum verification attempts: 5.
- Failed-attempt increments must commit even when the HTTP outcome is an authentication failure.
- Mark the challenge consumed exactly once.
- Prevent concurrent account creation through phone uniqueness and explicit conflict handling.
- Create only the server-selected CUSTOMER role; never accept a role from public login input.
- Reject blocked/deleted accounts; update phone verification and last-login state through domain methods.

For incomplete consumers, mark mobile verification without marking a successful full login or issuing a session. Repeated OTP verification for an incomplete registration must return the onboarding branch, not bypass profile collection.

### 5.3 Registration completion

Proposed input:

- Registration-only credential.
- Name, represented consistently with the existing customer first-name/last-name model; finalize whether a last name is mandatory.
- Date of birth.
- Only explicitly approved additional required profile details.

No password, email, or email verification is required. Do not make addresses, marketing consent, or other optional data mandatory without an explicit product requirement.

Validation:

- Require a nonblank name and enforce agreed length limits.
- Require a valid date of birth that is not in the future.
- Define any minimum-age/business eligibility rule separately; do not invent one.
- Treat date of birth as a calendar date, not an instant.
- Reject expired, consumed, or wrong-purpose registration credentials.
- Prevent duplicate customer profiles for the same account with an approved database uniqueness constraint.
- Make retries recoverable without creating duplicate profiles, roles, or session families.

Completion order:

1. Validate the registration credential through the identity module's approved API.
2. Persist required customer profile data in a customer-local transaction.
3. Ask identity to finalize the verified registration through its approved API.
4. Identity records registration completion, consumes the registration credential, assigns the CUSTOMER role if necessary, creates the initial session/token, and produces the token result in an identity-local transaction.
5. Return the access token and issue the refresh cookie only after successful finalization.

The customer controller owns this orchestration; identity never calls customer internals. Do not wrap these writes in a cross-module transaction. Define recovery for a saved profile followed by failed identity finalization: the same pending registration can safely retry, and subsequent OTP verification can resume onboarding until finalization succeeds.

Before implementation, approve the exact completion marker, API contracts, and recovery design. There must be no publicly callable identity operation that accepts an arbitrary client assertion that a profile is complete.

### 5.4 Refresh

- Read the refresh value only from its cookie.
- Require valid CSRF material.
- Return a new access token and replace the refresh cookie.
- Return generic authentication failures without exposing token-history details.
- Use `Cache-Control: no-store` for token responses and CSRF bootstrap responses.

### 5.5 Logout

- Revoke the entire current session/token family, not only its latest token.
- Clear the refresh cookie.
- Keep the operation idempotent for a missing/already-revoked session after CSRF validation.
- Do not require a still-valid access token for cookie-based logout.
- Browser clears its in-memory access token.

### 5.6 Error conventions

Use the project's established error envelope, with stable error codes and no sensitive details.

| Status | Intended use |
|---|---|
| 400 | Malformed input |
| 401 | Invalid OTP/authentication or unusable refresh credential |
| 403 | CSRF failure or authenticated authorization denial |
| 429 | OTP/refresh abuse limits; include retry guidance where appropriate |
| 503 | Temporary delivery-provider failure |

Finalize account-status responses without introducing an account-enumeration channel.

## 6. Session persistence and reuse detection

### 6.1 Proposed data design

Keep `identity.session` as the stable login-session/token-family record. Add a module-owned refresh-token history table in a new migration.

Suggested responsibilities:

**Session**

- ID and owning account ID.
- Creation time and absolute expiry.
- Revocation time and optional reason.
- Device/IP metadata.

**Refresh-token history**

- Token record ID.
- Owning session ID.
- Unique token hash.
- Issuance and expiry times.
- Consumption/rotation time.
- Optional successor token-record ID for auditability.

Foreign keys remain inside the identity schema. No customer-table references.

The existing session hash column needs an explicit migration strategy: either remove it after safe transition or redefine its role without creating two conflicting sources of truth. Confirm whether existing sessions are disposable; do not assume the database is empty.

Retain consumed token hashes until the associated session's replay-detection retention window ends. Unknown tokens cannot reliably identify a session and must not trigger arbitrary account-wide revocation.

### 6.2 Refresh transaction

1. Hash the presented token and find its retained record.
2. Obtain the relevant session lock and re-read token state under a consistent locking strategy.
3. Reject missing, expired, or revoked sessions and non-active accounts.
4. If a previously consumed token is presented, revoke its session family.
5. Otherwise mark the current token consumed.
6. Create a successor token record with a unique hash and the unchanged absolute session deadline.
7. Commit token consumption and successor creation atomically.
8. Return the access token and replacement cookie only after successful persistence.

Every path that changes a token family uses the same lock order. Unknown/expired credentials must fail without producing a successor.

Important transaction rule: replay-triggered revocation must commit before the failure response. Throwing a rollback-triggering exception inside the same transaction must not undo that revocation. Apply the same principle to failed OTP-attempt accounting.

### 6.3 Parallel refresh requests

Proposed policy: strict single-use tokens, without a replay grace period.

- The frontend performs one refresh at a time within a tab.
- Coordinate refresh across tabs where possible.
- A duplicate request using a consumed token is treated as replay and can revoke the family, including a just-issued successor.
- This prioritizes replay containment over tolerance for concurrent or retried requests.
- A lost successful refresh response can force reauthentication because the client retains an already-consumed token.

Approve this trade-off before implementation. Do not silently introduce a grace window or store raw successor tokens to replay responses.

### 6.4 Revocation semantics

- Logout: revoke current session family.
- Logout-all: revoke all sessions for the authenticated account.
- Replay: revoke the affected session family, not every device by default.
- Account blocking/deletion: prevent future refresh and revoke sessions through an explicit identity-owned use case.
- Existing stateless access tokens can remain usable for up to the access-token lifetime.

Immediate access-token invalidation would require an additional account/session-state check or revocation mechanism and is not included in this default design.

## 7. Module boundaries and internal structure

Keep all implementation under `identity/internal/`:

- `web`: controllers and HTTP-specific cookie/error adaptation.
- `dto`: immutable HTTP request/response records.
- `service`: OTP, authentication, session lifecycle, and token orchestration.
- `entity`: account/session/challenge/token-history state.
- `repository`: identity-owned persistence.
- `enums`: internal purposes and revocation reasons.
- `config`: typed security/token settings and security integration.
- `exception`: identity-specific failures.

Use meaningful domain operations for challenge consumption, login eligibility, token rotation, and revocation rather than unrestricted setters.

Expose only intentional immutable contracts:

- `identity/api`: limited registration-credential validation and registration-finalization operations for the customer-owned onboarding flow, using immutable results and identifiers.
- `identity/events`: a past-tense customer-account registration fact, with an approved event name and minimal immutable payload.

Required profile data belongs to customer, not identity. Customer may depend on the approved identity API and events; identity retains no customer dependency. Update exact allowed dependencies only after approval.

An optional account-created event may support idempotent creation of a pending customer shell, but that shell is not completed registration. Required profile persistence and registration finalization must precede first token issuance. Do not rely solely on asynchronous customer provisioning to satisfy this requirement.

A registration-completed event, if needed, represents successful finalization and is published once for that fact, not on every login. Consumers remain idempotent. Do not introduce events solely to avoid an explicit onboarding contract.

## 8. Configuration and dependency gate

Before implementation:

1. Recheck pinned dependencies and their managed versions.
2. Verify compatible supported JWT issuance/validation and CSRF APIs in official documentation.
3. Present exact dependency coordinates and managed-version rationale for user approval if additions are needed.
4. Do not edit `pom.xml` or install dependencies automatically.

Bind implementation settings through validated, typed `@ConfigurationProperties`, not scattered `@Value` fields.

Proposed settings to define later:

- Access lifetime, refresh absolute lifetime, issuer, and audience.
- Signing-key references and permitted algorithms.
- Cookie name/path/security policy.
- Approved frontend origins.
- OTP expiry, attempt cap, resend cooldown, and abuse thresholds.
- Provider credentials through secret management, never committed values.

Validate invalid durations, missing keys, and unsafe production cookie/origin combinations at startup. The values in this plan are proposed defaults, not existing configuration keys.

## 9. Implementation sequence and approval gates

### Step 1 — Finalize decisions

Approve:

- Mobile OTP as the sole consumer authentication method is confirmed.
- Required registration details are name and date of birth; finalize name representation and any additional necessary fields.
- Approve the registration-only credential, completion marker, and recoverable customer-to-identity finalization contract.
- Endpoint names and request/response shapes.
- Same-site deployment assumptions and allowed origins.
- Access lifetime of 10 minutes and absolute session lifetime of 14 days.
- Strict rotation/replay policy and its multi-tab/network-retry trade-off.
- Delayed access-token invalidation after logout/blocking.
- Signing-key strategy and SMS provider.

### Step 2 — Dependency and schema proposal

- Resolve JWT/CSRF compatibility for the pinned project versions.
- Propose required dependency snippets without editing dependencies.
- Propose the new migration and existing-session transition policy.
- Obtain approval before dependency, schema, public-contract, or architectural changes.

### Step 3 — Domain and persistence foundation

- Add account, OTP, and pending-registration lifecycle operations.
- Add registration-credential persistence and an explicit durable completion marker.
- Add token-history persistence and session lifecycle operations.
- Define one locking strategy for refresh, replay, and revocation.
- Preserve attempt/revocation updates on failure.

### Step 4 — Token and browser security foundation

- Implement supported JWT issuance/validation and secure opaque-token generation/hashing.
- Implement cookie creation/clearing.
- Implement CSRF bootstrap and validation.
- Apply explicit CORS and bearer-only route policy.
- Add typed, validated configuration and secret references.

### Step 5 — Mobile OTP and registration vertical slice

- Implement throttled request and verification flows.
- Integrate delivery without database transactions spanning remote calls.
- After OTP verification, resolve completed-registration state.
- For registered consumers, persist a login session and issue tokens directly.
- For incomplete consumers, issue only a registration credential.
- Implement required customer profile capture and recoverable identity finalization.
- Assign the customer role and issue first access/refresh tokens only after successful registration completion.
- Publish any approved completed-registration event once.

### Step 6 — Session lifecycle vertical slice

- Implement refresh, rotation, replay detection, logout, and logout-all.
- Add expired-session/token-history retention and cleanup policy.
- Add safe security diagnostics without credential leakage.

### Step 7 — Verification and frontend handoff

- Add focused tests and API handoff documentation within approved file scope.
- Record actual verification results separately from planned tests.
- Do not execute build, compile, lint, or test commands unless the user explicitly requests a specific command.

## 10. Planned verification matrix

### Token validation

- Valid JWT accepted; wrong signature/algorithm, issuer, or audience rejected.
- Expired or malformed JWT rejected.
- Client-supplied roles cannot elevate privileges.
- Raw refresh tokens never appear in response JSON, database rows, or logs.

### OTP

- Expiry, maximum attempts, resend limits, and purpose binding.
- Failed-attempt increments survive authentication failures.
- Concurrent consumption succeeds only once.
- Concurrent first-login account creation respects phone uniqueness.
- Blocked/deleted accounts cannot obtain a new session.
- Delivery failures and normalization errors have defined responses.
- Password and email verification are never required by the consumer authentication flow.
- Existing completed consumers receive tokens immediately after valid OTP verification.
- New/incomplete consumers receive no access/refresh tokens before required profile completion.
- OTP-verified registration credentials cannot authenticate business requests or change the verified mobile identity.
- Expired/consumed registration credentials and concurrent completion attempts are handled safely.
- Duplicate profiles are prevented; profile-save/finalization failures can recover without bypassing required details.
- Missing name, invalid/future date of birth, and missing approved required fields reject completion.

### Refresh and revocation

- Successful refresh consumes exactly one token and creates one successor.
- Replayed consumed tokens revoke the correct family, with revocation committed.
- Unknown tokens do not revoke unrelated sessions.
- Concurrent refresh and refresh-versus-logout follow the documented lock/policy.
- Absolute expiry never extends during rotation.
- Logout and logout-all invalidate the intended refresh sessions only.
- Cleanup retains enough history for the documented replay-detection window.

### Browser security

- Missing/invalid CSRF material rejects protected auth requests.
- SameSite and HttpOnly are not treated as replacements for CSRF validation.
- Disallowed origins cannot perform credentialed API reads.
- Cookie attributes and deletion identity match.
- Bearer-only APIs never silently fall back to cookie authentication.
- Page reload can bootstrap CSRF and refresh without a persisted access token.
- Token/CSRF responses are not cached.

### Architecture and runtime

- Module verification preserves closed modules and exact dependencies.
- Customer profile ownership is preserved; onboarding uses approved identity contracts with explicit retry/recovery.
- No cross-module entity/repository access or cross-module atomic writes.
- Native-image/AOT compatibility is verified for the selected JWT and security integration.

## 11. Completion criteria

Phase 1 identity is complete when:

- Mobile OTP is the only consumer authentication method; no password or email verification is required.
- Registered consumers receive a memory-held access token and HttpOnly refresh cookie immediately after successful OTP verification.
- New consumers receive those tokens only after submitting valid name, date of birth, and all approved required registration details.
- Incomplete registrations are resumable and never mistaken for completed registrations.
- Cookie-authenticated operations enforce CSRF protection.
- Refresh rotation and retained-history replay detection work transactionally.
- Logout semantics and stateless JWT revocation limitations are documented.
- Account state, role assignment, throttling, and secret handling meet the agreed policy.
- Approved migrations and dependencies preserve existing project constraints.
- Tests cover the matrix above, with executed/unexecuted checks reported honestly.
- Frontend documentation specifies credentials, CSRF bootstrap, refresh coordination, errors, and logout behavior.

## 12. References and documentation limitations

- [Spring Security: CSRF](https://docs.spring.io/spring-security/reference/features/exploits/csrf.html)
- [Spring Security: Servlet CSRF integration](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html)
- [Spring Security: JWT resource server](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html)

Official Spring Security documentation was consulted through Context7 for cookie-based CSRF risks and supported JWT validation concepts. The retrieved documentation was not pinned to the project's exact managed Spring Security version. Version-specific implementation APIs and dependency coordinates remain a prerequisite, not a verified outcome of this plan.
