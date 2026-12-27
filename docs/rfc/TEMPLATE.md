# RFC-NNN: [Feature Name]

**Date:** YYYY-MM-DD | **Status:** PROPOSED / APPROVED / IMPLEMENTED  
**Modules:** `<module-names>` | **Related ADRs:** `docs/adr/...`

## 1. Problem Statement
[2-3 lines explaining the user problem or architectural bottleneck being solved.]

## 2. Non-Goals
- [Explicitly declare what will NOT be built in this iteration.]
- [Out-of-scope boundaries.]

## 3. Data Model & Migrations
- **Flyway Migration:** `V<NN>__<descriptive_name>.sql`
- **Tables Added / Modified:** `<schema>.<table>` (key columns)
- **Constraints & Indexes:** `pk_`, `uq_`, `chk_`, `idx_` and the query pattern each supports.

## 4. API Contract
- **Endpoint(s):** `METHOD /api/v1/...` (Auth / Role)
- **Request DTO:** Key fields and validation rules.
- **Response DTO:** Key fields and status codes (`200`, `201`).
- **Handled Error Codes:** `400 Bad Request`, `401/403`, `404`, `409 Conflict`, `422 Unprocessable Entity`.

## 5. Concurrency & Failure Modes
- **Duplicate Requests / Retries:** [Idempotency key scope, payload canonicalization, conflict rule.]
- **Concurrent Updates:** [Optimistic `@Version` or pessimistic `SELECT FOR UPDATE` lock strategy.]
- **Downstream / Third-Party Failures:** [Strict timeouts, bounded retries, fallback, or outbox reconciliation.]

## 6. Trade-offs & Rollout / Rollback
- **Trade-offs:** [Why this approach was chosen and what alternative was rejected.]
- **Rollout:** [Expand-and-Contract / backward-compatible migration / feature flag.]
- **Rollback:** [Revert container to previous OCIR digest; schema remains compatible with previous image.]
