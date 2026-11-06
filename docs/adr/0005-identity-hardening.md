# ADR-0005: Identity Hardening and Operational Defaults

## Status

Accepted

## Context

An architecture review of the identity module found production-facing risks in the initial
implementation:

- A committed default bootstrap administrator phone number and password.
- Development OTP/invitation delivery silently selected outside the `dev` profile, including raw
  secret values in INFO logs.
- External delivery side effects executed before the owning transaction committed.
- No optimistic locking on the account aggregate and no atomic guard for invitation acceptance.
- Password login had no failed-attempt lockout and the unauthenticated endpoints had no request
  limiting.
- Actuator health details were public.
- The public `IdentityAuthentication` contract leaked the module-internal `IdentityException`.
- Success responses did not populate the `meta.traceId` promised by ADR-0003.

These are security and operational corrections; module ownership and the dependency graph from
ADR-0002 do not change.

## Decision

### Credentials and delivery

- No bootstrap administrator credentials are committed. `IDENTITY_BOOTSTRAP_ADMIN_PHONE` and
  `IDENTITY_BOOTSTRAP_ADMIN_PASSWORD` must be supplied together and the password must have at
  least 12 characters. Supplying only one of them fails startup.
- Development delivery adapters exist only under the `dev` profile. A non-`dev` startup fails
  until a production SMS/invitation adapter is provided. Development adapters log only the masked
  recipient at INFO; raw OTP codes and invitation tokens are logged at DEBUG.
- OTP and invitation delivery runs after commit through `AfterCommitActions`. Delivery failure is
  logged and does not fail the committed business transaction. Durable, retryable delivery still
  requires the outbox workflow described in ADR-0004.

### Concurrency

- `identity_account` carries a JPA `@Version` column so concurrent role and account mutations fail
  with an optimistic lock instead of silently overwriting each other.
- Invitation acceptance uses a conditional update on `identity_invitation.status = 'CREATED'`.
  Parallel acceptance attempts cannot both consume the same invitation.

### Login protection

- Password login locks an account for `identity.auth.login-lock-duration` after
  `identity.auth.login-max-attempts` failed attempts. Failure counters are recorded in a separate
  transaction so the counter survives the rejected login.
- Unauthenticated identity endpoints are limited per remote address and endpoint by
  `IdentityRateLimitFilter`. The default is 30 requests per minute. The limiter stores windows in
  memory, so it protects one instance only. A multi-instance deployment must add an edge limiter or
  a shared-store limiter; the application must not treat the in-memory limiter as a distributed
  control.

### HTTP and contracts

- `/actuator/health` and its probes remain public; health details are shown only to authenticated
  callers, and other actuator endpoints require authentication.
- `IdentityAuthentication` returns `Optional<AuthenticatedIdentity>` for token resolution and uses
  `IdentityApiException` for contract failures. `IdentityAdministration` and `IdentityRoleManagement`
  translate domain failures to the same contract. Domain exceptions no longer cross a public
  identity API.
- The success envelope populates `meta.traceId` consistently with ADR-0003.

### Accepted design choices

- `identity.api` enums (`IdentityRole`, `ScopeType`, `ClientApplication`) are the module's shared
  vocabulary and are used by the domain. This is deliberate and does not widen the module boundary:
  the types remain in the named `api` interface and the domain does not depend on another module.
- The JPA event publication schema is owned by Flyway migration V2. Spring Modulith's JDBC schema
  initialization property is not used, because the application uses the JPA event publication
  registry.

## Alternatives considered

### Keep development delivery as the default outside `dev`

Rejected: it makes a production deployment silently undeliverable and writes OTP and invitation
secrets into application logs.

### JWT access tokens

Rejected in ADR-0004 for immediate revocation. This ADR does not change that decision.

### Distributed rate limiting in this iteration

Deferred: it requires an external shared store or an edge gateway. The in-memory limiter is an
explicit single-instance control and is documented as such.

### Optimistic locking on every aggregate

Not adopted generically. The account aggregate owns concurrent role and credential changes and is
the first place where lost updates change authorization state.

## Consequences

- Production cannot start without a real delivery adapter. This is intentional fail-fast behavior.
- Bootstrap administration is explicit and cannot rely on a known default password.
- Concurrent role changes surface as `409 Conflict` with a stable code instead of last-write-wins.
- Failed logins consume an update outside the login transaction; a database failure while counting
  failures does not authenticate the caller.
- Rate limiting is per instance; capacity planning and edge protection remain operational concerns.
- Delivery is after commit but still not durably retried. The outbox remains a prerequisite for
  production-grade delivery guarantees.
- Access-token authentication still reads the session and account and updates `last_used_at` on
  each authenticated request. A revocation-aware cache remains the documented optimization path
  from ADR-0004.

## Enforcement

- `V3__harden_identity_account.sql` owns the new account columns.
- `IdentityAccountEntity` uses `@Version`; `IdentityAccount` owns lock state checks.
- `InvitationRepository.markAccepted(...)` is the only invitation acceptance transition.
- `IdentityConfiguration` fails non-`dev` startup without a production delivery adapter.
- `IdentityRateLimitFilter` is registered in the identity security chain before bearer
  authentication.
- `IdentityExceptionHandler` maps `IdentityApiException` and optimistic-lock failures to the HTTP
  problem contract.
- `ApplicationModules.verify()` continues to enforce the module graph.
